#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <android/native_window.h>
#include <cassert>
#include <cstdio>
#include <vector>
#include <algorithm>
EGLBoolean chooseConfig(EGLDisplay d,const EGLint* attrs,EGLConfig* cfg,EGLint cap,EGLint* cnt){
 std::vector<EGLint> adapted;
 for(; *attrs!=EGL_NONE;attrs+=2){
  adapted.push_back(attrs[0]);
  adapted.push_back(attrs[0]==EGL_SURFACE_TYPE?EGL_PBUFFER_BIT:attrs[1]);
 }
 adapted.push_back(EGL_NONE);return eglChooseConfig(d,adapted.data(),cfg,cap,cnt);
}
EGLSurface fakeWindow(EGLDisplay d,EGLConfig c,ANativeWindow* w,const EGLint*){
 const EGLint attrs[]={EGL_WIDTH,w->width,EGL_HEIGHT,w->height,EGL_NONE};return eglCreatePbufferSurface(d,c,attrs);
}
#define eglChooseConfig chooseConfig
#define eglCreateWindowSurface fakeWindow
#include "video.cpp"
