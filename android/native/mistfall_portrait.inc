/* Read-only portrait pass for US Legaia. A relocated monster TMD identifies
 * its own texture page and palette row. Replay just those projected polygons,
 * in GPU submission order, into a small transparent tile. No framebuffer
 * reads, changes to the FIFO, persistent cache, or host access to model data. */
enum { MF_FACE_LIMIT = 768 };
typedef struct { int16_t x,y; uint8_t u,v; uint32_t color; } mf_corner;
typedef struct { mf_corner vertex[4]; uint8_t count, clut; } mf_polygon;
typedef struct {
   unsigned frame, count;
   mf_polygon polys[MF_FACE_LIMIT];
} mf_pose;
static unsigned mf_wanted;
static mf_pose mf_poses[8];

RETRO_API void mistfall_portrait_watch(unsigned slots)
{
   unsigned i;
   for (i=0; i<8; ++i)
      if (!(slots & (1u<<i)) || !(mf_wanted & (1u<<i))) mf_poses[i].count=0;
   mf_wanted=slots & 255;
}

static int mf_signed_xy(unsigned v)
{
   return (int)((v & 2047u) ^ 1024u) - 1024;
}

/* gpu.c has already checked the full polygon packet length and installed
 * the page and CLUT. GPU_FIFO_PEEK(0) is still the command itself. */
static void mf_portrait_draw(uint32_t rc)
{
   unsigned i, index=1, slot, cx;
   uint32_t mode=g_gpu.draw_mode.mode, palette=g_gpu.draw_mode.palette, color=rc;
   mf_pose *pose;
   mf_polygon *poly;
   if (GPU_RC_PRIMITIVE(rc)!=GPU_PRIMITIVE_POLYGON || !(rc & GPU_RC_TEXTURED) ||
       (rc & GPU_RC_TRANSPARENT) || GPU_DRAW_MODE_TEXTURE_MODE(mode)!=0 ||
       (mode & GPU_DRAW_MODE_TEXTURE_DISABLE)) return;
   slot=GPU_PALETTE_Y(palette)-484u;
   cx=GPU_PALETTE_X(palette);
   if (slot>=8 || !(mf_wanted & (1u<<slot)) || cx>=240 ||
       (mode & GPU_DRAW_MODE_TEXTURE_PAGE_MASK)!=21u+slot) return;
   pose=&mf_poses[slot];
   if (pose->frame!=g_system.frame_number)
   {
      /* Hold the first complete, substantial pose for the next host poll.
       * A model may render only every second or third emulated frame. */
      if (pose->count>=8 && pose->count<=MF_FACE_LIMIT) return;
      pose->count=0;
      pose->frame=g_system.frame_number;
   }
   if (pose->count>=MF_FACE_LIMIT) { pose->count=MF_FACE_LIMIT+1; return; }
   poly=&pose->polys[pose->count++];
   poly->count=(rc & GPU_RC_QUAD)?4:3;
   poly->clut=(uint8_t)cx;
   for (i=0; i<poly->count; ++i)
   {
      uint32_t xy,uv;
      mf_corner *v=&poly->vertex[i];
      if (i && (rc & GPU_RC_SHADED)) { color=GPU_FIFO_PEEK(index); ++index; }
      xy=GPU_FIFO_PEEK(index); ++index;
      uv=GPU_FIFO_PEEK(index); ++index;
      v->x=(int16_t)mf_signed_xy(xy);
      v->y=(int16_t)mf_signed_xy(xy>>16);
      v->u=(uint8_t)uv;
      v->v=(uint8_t)(uv>>8);
      v->color=(rc & GPU_RC_RAW_TEXTURE)?0x808080u:color;
   }
}

static unsigned mf_lit(unsigned channel, unsigned shift, const mf_corner *p,
                       float a, float b, float c)
{
   float light=a*((p[0].color>>shift)&255)+b*((p[1].color>>shift)&255)+c*((p[2].color>>shift)&255);
   unsigned result=(unsigned)(channel*light*(255.0f/(31.0f*128.0f))+0.5f);
   return result>255?255:result;
}

/* Normalise once per pose. PS1 GPU packets have already undergone the game's
 * skeletal transforms, projection and depth sorting, and use affine UVs. */
static int mf_pose_triangle(const mf_corner *p, unsigned slot, unsigned clut,
                            uint32_t *pixels, int *budget)
{
   int x,y,j,left=p[0].x,right=left,top=p[0].y,bottom=top;
   const int dx=p[1].x-left,dy=p[1].y-top,ex=p[2].x-left,ey=p[2].y-top;
   const int area=dx*ey-dy*ex;
   float inv;
   if (!area) return 1;
   inv=1.0f/area;
   for (j=1;j<=2;++j)
   {
      if (p[j].x<left) left=p[j].x;
      if (p[j].x>right) right=p[j].x;
      if (p[j].y<top) top=p[j].y;
      if (p[j].y>bottom) bottom=p[j].y;
   }
   *budget-=(right-left+1)*(bottom-top+1);
   if (*budget<0) return 0;
   for (y=top;y<=bottom;++y)
      for (x=left;x<=right;++x)
      {
         const int rx=x-p[0].x, ry=y-p[0].y;
         const float b=(rx*ey-ry*ex)*inv, c=(dx*ry-dy*rx)*inv, a=1.0f-b-c;
         unsigned u,v,tx,ty,pal,color,r,g,blue;
         if (a < -0.00001f || b<0 || c<0) continue;
         u=(unsigned)(a*p[0].u+b*p[1].u+c*p[2].u+0.5f);
         v=(unsigned)(a*p[0].v+b*p[1].v+c*p[2].v+0.5f);
         if (u>255 || v>255) return 0;
         tx=(5+slot)*64+(u>>2);
         ty=256+v;
         if (!mf->valid[ty][tx]) continue;
         pal=clut+((mf->ram[ty][tx]>>((u&3)*4))&15);
         if (!mf->valid[484+slot][pal]) continue;
         color=mf->ram[484+slot][pal];
         if (!color) continue;
         r=mf_lit(color&31,0,p,a,b,c);
         g=mf_lit((color>>5)&31,8,p,a,b,c);
         blue=mf_lit((color>>10)&31,16,p,a,b,c);
         pixels[y*MIST_FACE_SIZE+x]=0xff000000u|(r<<16)|(g<<8)|blue;
      }
   return 1;
}

RETRO_API int mistfall_portrait(unsigned slot, uint32_t *pixels, size_t count)
{
   int left=1024,top=1024,right=-1024,bottom=-1024,budget=250000,span;
   unsigned i,j,n,opaque=0,lit=0;
   float scale;
   mf_pose *pose;
   if (!mf || slot>=8 || !(mf_wanted & (1u<<slot)) || !pixels ||
       count!=MIST_FACE_SIZE*MIST_FACE_SIZE) return 0;
   pose=&mf_poses[slot];
   n=pose->count;
   if (n<8 || n>MF_FACE_LIMIT || pose->frame==g_system.frame_number) return 0;
   pose->count=0;
   for (i=0;i<n;++i)
      for (j=0;j<pose->polys[i].count;++j)
      {
         const mf_corner *v=&pose->polys[i].vertex[j];
         if (v->x<left) left=v->x;
         if (v->x>right) right=v->x;
         if (v->y<top) top=v->y;
         if (v->y>bottom) bottom=v->y;
      }
   if (right-left<6 || bottom-top<6 || right-left>384 || bottom-top>288) return 0;
   span=(right-left>bottom-top)?right-left:bottom-top;
   scale=(MIST_FACE_SIZE-9.0f)/span;
   memset(pixels,0,count*sizeof(*pixels));
   for (i=0;i<n;++i)
   {
      const mf_polygon *poly=&pose->polys[i];
      mf_corner p[4];
      for (j=0;j<poly->count;++j)
      {
         p[j]=poly->vertex[j];
         p[j].x=(int16_t)((p[j].x-0.5f*(left+right))*scale+0.5f*MIST_FACE_SIZE);
         p[j].y=(int16_t)((p[j].y-0.5f*(top+bottom))*scale+0.5f*MIST_FACE_SIZE);
      }
      if (!mf_pose_triangle(p,slot,poly->clut,pixels,&budget) ||
          (poly->count==4 && !mf_pose_triangle(p+1,slot,poly->clut,pixels,&budget))) return 0;
   }
   for (i=0;i<count;++i)
   {
      if (pixels[i]) ++opaque;
      if (pixels[i]&0xf0f0f0u) ++lit;
   }
   if (opaque<320 || lit<160) return 0;
   mf_wanted&=~(1u<<slot);
   return span;
}
