#pragma once
struct ANativeWindow { int width,height; };
inline int ANativeWindow_setBuffersGeometry(ANativeWindow*,int,int,int){return 0;}
