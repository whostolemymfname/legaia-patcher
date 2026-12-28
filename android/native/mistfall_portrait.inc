/* Read-only portrait pass for US Legaia. A relocated monster TMD identifies
 * its own texture page and palette row. Replay just those projected polygons,
 * in GPU submission order, into a small transparent tile. No framebuffer
 * reads, changes to the FIFO, persistent cache, or host access to model data. */
enum { MF_FACE_LIMIT = 768 };
typedef struct { float x,y; uint8_t u,v; uint32_t color; } mf_corner;
typedef struct { mf_corner vertex[4]; uint8_t count, clut; } mf_polygon;
typedef struct {
   unsigned frame, count, flags;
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
   if (!pose->count) pose->flags=g_settings.gpu_pgxp_enable ? MIST_POSE_PGXP : 0;
   poly=&pose->polys[pose->count++];
   poly->count=(rc & GPU_RC_QUAD)?4:3;
   poly->clut=(uint8_t)cx;
   for (i=0; i<poly->count; ++i)
   {
      uint64_t word;
      uint32_t xy,uv;
      mf_corner *v=&poly->vertex[i];
      if (i && (rc & GPU_RC_SHADED)) { color=GPU_FIFO_PEEK(index); ++index; }
      /* The high word carries the vertex source address. Peek only,
       * while the renderer still owns the full packet. */
      word=FIFO_PEEK(g_gpu.fifo,index); ++index;
      xy=(uint32_t)word;
      uv=GPU_FIFO_PEEK(index); ++index;
      v->x=(float)mf_signed_xy(xy);
      v->y=(float)mf_signed_xy(xy>>16);
      if (pose->flags & MIST_POSE_PGXP)
      {
         const int x=(int)v->x+g_gpu.drawing_offset_x, y=(int)v->y+g_gpu.drawing_offset_y;
         float px,py,w;
         /* Same XY lookup as gpu_hw.c. The return value describes W only.
          * Missing XY already yields the original integer pair. Ignore
          * outliers from stale PGXP entries and undo the framebuffer offset. */
         pgxp_get_precise_vertex((uint32_t)(word>>32),xy,x,y,&px,&py,&w);
         if (px>=x-2 && px<=x+2 && py>=y-2 && py<=y+2)
         {
            v->x=px-g_gpu.drawing_offset_x;
            v->y=py-g_gpu.drawing_offset_y;
            if (v->x!=(int)v->x || v->y!=(int)v->y) pose->flags|=MIST_POSE_SUBPIXEL;
         }
      }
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
   const float dx=p[1].x-p[0].x,dy=p[1].y-p[0].y,ex=p[2].x-p[0].x,ey=p[2].y-p[0].y;
   const float area=dx*ey-dy*ex;
   float inv;
   if (area>-0.00001f && area<0.00001f) return 1;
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
         /* Evaluate coverage at the center of each output pixel. */
         const float rx=x+0.5f-p[0].x, ry=y+0.5f-p[0].y;
         const float b=(rx*ey-ry*ex)*inv, c=(dx*ry-dy*rx)*inv, a=1.0f-b-c;
         unsigned u,v,tx,ty,pal,color,r,g,blue;
         if (a < -0.00001f || b < -0.00001f || c < -0.00001f) continue;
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

RETRO_API int mistfall_portrait(unsigned slot, uint32_t *pixels, size_t count, uint32_t *flags)
{
   float left=2048,top=2048,right=-2048,bottom=-2048,span;
   int budget=250000;
   unsigned i,j,n,opaque=0,lit=0;
   float scale;
   mf_pose *pose;
   if (flags) *flags=0;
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
         p[j].x=(p[j].x-0.5f*(left+right))*scale+0.5f*MIST_FACE_SIZE;
         p[j].y=(p[j].y-0.5f*(top+bottom))*scale+0.5f*MIST_FACE_SIZE;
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
   if (flags) *flags=pose->flags;
   return (int)(span*256.0f+0.5f);
}
