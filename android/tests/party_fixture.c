// Synthetic libretro test core; compile against the public libretro.h.
// This test double reports the expected core name to exercise the status filter. It does not emulate a PS1.
#include "libretro.h"
#include <string.h>
#include <unistd.h>
static uint8_t ram[2097152];
static retro_video_refresh_t video;
static uint16_t pix[320*240];
static void word(int a,unsigned value){ram[a]=value&255;ram[a+1]=value>>8;}
static void number(int a,unsigned value){word(a,value);word(a+2,value>>16);}
void retro_init(void){}
void retro_deinit(void){}
unsigned retro_api_version(void){return RETRO_API_VERSION;}
void retro_get_system_info(struct retro_system_info* i){
 *i=(struct retro_system_info){"SwanStation","testfixture","fixture",true,false};
}
void retro_get_system_av_info(struct retro_system_av_info* i){
 *i=(struct retro_system_av_info){{320,240,320,240,4.f/3.f},{60,44100}};
}
void retro_set_environment(retro_environment_t e){}
void retro_set_video_refresh(retro_video_refresh_t f){video=f;}
void retro_set_audio_sample(retro_audio_sample_t f){}
void retro_set_audio_sample_batch(retro_audio_sample_batch_t f){}
void retro_set_input_poll(retro_input_poll_t f){}
void retro_set_input_state(retro_input_state_t f){}
void retro_set_controller_port_device(unsigned p,unsigned d){}
void retro_reset(void){}
size_t retro_serialize_size(void){return 0;}
bool retro_serialize(void*p,size_t n){return false;}
bool retro_unserialize(const void*p,size_t n){return false;}
void retro_cheat_reset(void){}
void retro_cheat_set(unsigned i,bool e,const char* c){}
void retro_run(void){
 usleep(14000);
 video(pix,320,240,640);
}
bool retro_load_game(const struct retro_game_info *i){
 number(0x84570,432000);number(0x8459c,3456);
 ram[0x84594]=2;ram[0x84598]=0;ram[0x84599]=1;
 for(int k=0;k<2;k++){
  int a=0x84708+0x414*k;
  ram[a+0x130]=12+k;
  word(a+0x104,500);word(a+0x106,400+k);word(a+0x108,90);word(a+0x10a,65);word(a+0x10e,19);
 }
 word(0x7b83c,3);
 if(strstr(i->path,"Battle")){
  word(0x7b83c,0x15);ram[0x7bd10]=2;ram[0x7bd11]=1;
  number(0x7bd24,0x800eb654);ram[0xeb654]=2;ram[0xeb655]=2;ram[0x7bd71]=0xff;
  for(int j=0;j<5;j++){
   int p=0xec9e8+0x2d4*j;
   number(0x1c9370+4*j,0x80000000+p);
   word(p+0x14c,88-j);word(p+0x14e,105+j);word(p+0x150,19);word(p+0x152,32);word(p+0x170,67+j);
  }
 }
 return true;
}
bool retro_load_game_special(unsigned type,const struct retro_game_info* inf,size_t n){return false;}
void retro_unload_game(void){}
unsigned retro_get_region(void){return RETRO_REGION_NTSC;}
void* retro_get_memory_data(unsigned id){return id==RETRO_MEMORY_SYSTEM_RAM?ram:0;}
size_t retro_get_memory_size(unsigned id){return id==RETRO_MEMORY_SYSTEM_RAM?sizeof ram:0;}
