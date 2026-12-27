"""Draw-time indexed page replacements for the pinned SwanStation GL renderer."""
import shutil


def apply(here, core):
    def edit(file, *changes):
        path = core / file
        text = path.read_text(encoding='utf-8')
        for old, new in changes:
            if text.count(old) != 1:
                raise ValueError(f"Unexpected {file} near {old[:48]}")
            text = text.replace(old, new)
        path.write_text(text, encoding='utf-8')

    # Pointers into the sorted replacement list are borrowed until reload.
    edit('texture_replacements.h',
         ('void texture_replacements_reload(void);',
          'void texture_replacements_reload(void);\nuint32_t mistfall_replacement_generation(void);'))
    edit('texture_replacements.c',
         ('static replacement_set_t s_vram_writes;', '''static replacement_set_t s_vram_writes;
static uint32_t s_mistfall_generation;
uint32_t mistfall_replacement_generation(void) { return s_mistfall_generation; }'''),
         ('   memset(&s_vram_writes, 0, sizeof(s_vram_writes));',
          '   ++s_mistfall_generation;\n   memset(&s_vram_writes, 0, sizeof(s_vram_writes));'),
         ('   free_set(&s_vram_writes);', '   ++s_mistfall_generation;\n   free_set(&s_vram_writes);'))

    # Compile additional shader variants lazily. Leave normal draws with their
    # original sampler and skip the second texture lookup entirely.
    signature = '''void gl_shader_batch_fragment(gl_shader_text_t *text, GPUTextureMode texture_mode, GPUTextureFilter filter,
      bool dual_source)'''
    extra = (signature, signature[:-1] + ', bool indexed)')
    edit('gl_shaders.h', extra)
    edit('gl_shaders.c', extra,
         ('   add_define(text, "PALETTE", is_4bit || is_8bit);',
          '''   add_define(text, "PALETTE", is_4bit || is_8bit);
   if (indexed)
      ADD_LITERAL(text, "#define MIST_INDEXED 1\\nuniform sampler2D mistPage;\\n");'''),
         ('   "    semitransparent = (texcol.a >= 0.5);\\n"', r'''   /* The game's palette still determines the mask, discard, and PS1 blending.
    * Apply the window to whole texel coordinates, keeping fractional UVs
    * for detail above 1x. PNG row zero is the first row in memory. */
   "    #ifdef MIST_INDEXED\n"
   "      float2 uv = coords;\n"
   "      if (u_uv_limits != 0u || TEXTURE_FILTERING != 0)\n"
   "        uv = clamp(uv, v_uv_limits.xy, v_uv_limits.zw + float2(0.9999));\n"
   "      float2 sub = RESOLUTION_SCALE == 1u ? float2(0.5) : fract(uv);\n"
   "      float2 base = float2(ApplyTextureWindow(FloatToIntegerCoords(uv)));\n"
   "      float4 hd = SAMPLE_TEXTURE(mistPage, (base + sub) / 256.0);\n"
   "      texcol.rgb = mix(texcol.rgb, hd.rgb, hd.a);\n"
   "    #endif\n"
   "    semitransparent = (texcol.a >= 0.5);\n"'''))

    shutil.copyfile(here/'gl_indexed.inc', core/'gl_indexed.inc')
    edit('gpu_hw_opengl.c',
         ('} s_gl;', '} s_gl;\n\n#include "gl_indexed.inc"'),
         ('   gpu_hw_draw,', '   mistfall_gl_draw,'),
         ('\n   gl_texture_destroy(&s_gl.replacement);',
          '\n   gl_texture_destroy(&s_gl.replacement);\n   mistfall_release_pages();'),
         ('batch_programs[GPU_TEXTURE_FILTER_COUNT][2][NUM_TEXTURE_MODES];',
          'batch_programs[GPU_TEXTURE_FILTER_COUNT][2][NUM_TEXTURE_MODES][2];'),
         ('batch_program(gpu_hw_render_mode_t mode, GPUTextureMode texture_mode)',
          'batch_program(gpu_hw_render_mode_t mode, GPUTextureMode texture_mode, bool indexed)'),
         ('program = &s_gl.batch_programs[filter][dual_source][texture_mode];',
          'program = &s_gl.batch_programs[filter][dual_source][texture_mode][indexed];'),
         ('gl_shader_batch_fragment(&s_gl.fragment_text, texture_mode, filter, dual_source);',
          'gl_shader_batch_fragment(&s_gl.fragment_text, texture_mode, filter, dual_source, indexed);'),
         ('      *program = make_program(&s_gl.vertex_text, &s_gl.fragment_text, prepare_batch_program);',
          '''      *program = make_program(&s_gl.vertex_text, &s_gl.fragment_text, prepare_batch_program);
      if (*program && indexed)
         gl_program_set_sampler(*program, "mistPage", 1);'''),
         ('!batch_program((gpu_hw_render_mode_t)mode, (GPUTextureMode)texture_mode)',
          '!batch_program((gpu_hw_render_mode_t)mode, (GPUTextureMode)texture_mode, false)'),
         ('            gl_program_delete(&s_gl.batch_programs[filter][dual_source][texture_mode]);',
          '''         {
            gl_program_delete(&s_gl.batch_programs[filter][dual_source][texture_mode][0]);
            gl_program_delete(&s_gl.batch_programs[filter][dual_source][texture_mode][1]);
         }'''),
         ('   const GLuint program = batch_program(mode, g_gpu_hw.batch.texture_mode);',
          '''   GLuint program = 0;
   if (s_indexed.batch)
   {
      program = batch_program(mode, g_gpu_hw.batch.texture_mode, true);
      if (program)
      {
         glActiveTexture(GL_TEXTURE1);
         gl_texture_bind(&s_indexed.batch->image);
         glActiveTexture(GL_TEXTURE0);
         mistfall_indexed_batch(s_indexed.batch->hash,s_indexed.batch->automatic);
      }
   }
   if (!program)
      program = batch_program(mode, g_gpu_hw.batch.texture_mode, false);'''))
