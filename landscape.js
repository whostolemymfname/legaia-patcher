// A small procedural ink landscape. Draw once, never animate in the background.
(()=>{
 const c=document.querySelector('#mist'),ctx=c.getContext('2d');
 c.width=2280;c.height=470;ctx.scale(2,2);
 let seed=371347;
 const rand=()=>((seed=(1664525*seed+1013904223)>>>0)/4294967296);
 const pi=Math.PI;
 const grad=(g,stops)=>{for(let [n,col] of stops)g.addColorStop(n,col);return g};
 const line=(d,col,w=1)=>{ctx.strokeStyle=col;ctx.lineWidth=w;ctx.stroke(new Path2D(d))};
 const path=(d,col)=>{ctx.fillStyle=col;ctx.fill(new Path2D(d))};
 const ellipse=(x,y,rx,ry,col,r=0)=>{ctx.fillStyle=col;ctx.beginPath();ctx.ellipse(x,y,rx,ry,r,0,pi*2);ctx.fill()};
 const glow=(x,y,r,col)=>{ctx.fillStyle=grad(ctx.createRadialGradient(x,y,0,x,y,r),[[0,col],[1,'#c5fff000']]);ctx.fillRect(x-r,y-r,r*2,r*2)};
 ctx.fillStyle=grad(ctx.createLinearGradient(0,0,0,234),[[0,'#0a2439'],[.36,'#357983'],[.65,'#a7d9be'],[.73,'#ffe9ad'],[1,'#164762']]);ctx.fillRect(0,0,1140,236);
 const sun=697;
 glow(sun,107,233,'#ffdf8ec7');glow(sun,107,116,'#ffe7acb8');
 ellipse(sun,107,47,47,'#fff2bc');
 for(let i=0;i<150;i++)ellipse(420+rand()*720,rand()*108,rand()*.85,.65,'#fffcdd94');
 for (let i=0;i<60;i++) {
   let x=400+rand()*710,y=70+rand()*80;
   ellipse(x,y,10+rand()*90,rand()*2,'#fff8bd29',-.065);
 }
 function hill(x0,y,h,l,col) {
   const d=Array.from({length:l+1},(_,i)=>[x0+10*i,y-(Math.sin(i*.17+h)*.32+Math.cos(i*.52-h)*.2+Math.sin(i*.046+h*2)*.26+rand()*.14)*h]);
   path('M'+d.join(' L')+' V240 H'+x0+'Z',col);
 }
 hill(0,127,50,115,'#5989859e');
 hill(0,158,47,115,'#33717a');
 // Band of fog between the ridges.
 ctx.fillStyle=grad(ctx.createLinearGradient(0,134,0,191),[[0,'#ccffcf00'],[1,'#c8e8bcce']]);ctx.fillRect(0,134,1140,58);
 hill(0,170,30,115,'#255969');
 for(let i=0;i<60;i++) {
   const x=rand()*1140,y=160+rand()*40;
   ellipse(x,y,30+rand()*140,rand()*3,'#acdabe33',-.065);
 }
 ctx.fillStyle=grad(ctx.createLinearGradient(0,189,0,235),[[0,'#9ec7a8'],[1,'#2b586b']]);ctx.fillRect(0,189,1140,47);
 for(let i=0;i<380;i++)ellipse(sun+(rand()-.5)*680,189+rand()*50,1+rand()*29,rand()*.65,'#d2ffe649');
 for(let i=0;i<125;i++)ellipse(sun+(rand()-.5)*90,189+rand()*50,rand()*22,rand()*.7,'#fff0ba99');
 function pine(x,y,h){
   let d='M'+x+' '+(y-h);
   for(let s of [1,-1]){
     d+=' M'+x+' '+(y-h);
     for(let i=1;i<=8;i++)d+=' L'+(x+s*(.03+i*(.01+rand()*.012))*h)+' '+(y-h+i*h/8)+' l'+(-s*h*.06)+' '+(-h*.007);
     d+=' L'+x+' '+y+'Z';
   }
   path(d,'#0f3040');
 }
 for(let i=0;i<110;i++){
   const x=800+rand()*340, h=Math.max(0,(x-1010)*.5)+(x>995?40:13)*rand();
   pine(x,212-(x-800)*.05,h+2);
 }
 const ink='#071d29';
 path('M721 235 Q811 220 835 207 Q876 188 906 190 Q919 181 956 181 L995 176 1035 177 1140 157 V235 Z',ink);
 for(let i=0;i<180;i++){
   let x=780+rand()*360,y=227-(x-780)*.207+rand()*4;
   ellipse(x,y,2+rand()*14,2+rand()*4,ink);
 }
 // Bent trunk, fork and long exposed roots.
 path('M855 204 Q933 184 928 152 Q927 140 918 128 Q910 116 864 117 Q831 116 796 94 Q849 115 871 108 Q849 100 844 76 Q855 103 890 110 Q918 116 932 127 Q947 115 936 93 Q918 70 885 61 Q926 63 945 90 Q964 73 958 48 Q978 71 955 97 Q952 118 989 97 Q1011 82 1012 48 Q1027 81 1002 102 Q1028 94 1060 67 Q1043 94 1004 111 Q956 125 954 153 Q956 182 1025 192 Q978 192 939 177 Q931 198 855 204Z',ink);
 for(let i=0;i<7;i++){
   let x=940+rand()*8;
   line('M'+(867+i*5)+' 201 Q'+(954-i*3)+' 177 '+x+' 143 Q'+(x+1)+' 129 '+(992+i*4)+' 104','#34565388',.9);
 }
 const branch=(x,y,a,len,w,depth)=>{
   const endX=x+Math.cos(a)*len,endY=y+Math.sin(a)*len*.68;
   line('M'+x+' '+y+' Q'+((x+endX)*.5)+' '+(y+(rand()-.6)*len*.35)+' '+endX+' '+endY,ink,w);
   if(depth>0){
     branch(endX,endY,a+rand()*.95-.21,len*.72,w*.68,depth-1);
     branch(endX,endY,a-rand()*.92+.1,len*.69,w*.63,depth-1);
   }else{
     const r=rand()*8+6;
     for(let j=0;j<17;j++)ellipse(endX+(rand()-.5)*r*3,endY+(rand()-.5)*r*1.4,r*rand()*.7+1,1+rand()*r*.24,j%3?'#0b3035':'#134545',-.3);
   }
 };
 for(const [x,y,a,len] of [[865,111,-2.86,37],[894,110,-2.21,40],[940,99,-2.0,53],[943,93,-1.3,44],[985,104,-.89,51],[995,105,-.49,58],[860,107,-2.42,54],[961,113,-.43,33]])branch(x,y,a,len,5,5);
 for(let i=0;i<130;i++){
    let x=780+rand()*334,y=rand()*101;
    if(y<30+48*Math.sin(pi*(x-780)/334)) {
      ellipse(x,y,rand()*10+3,1+rand()*4,'#2f74644a',-.31);
    }
 }
 for(let i=0;i<9;i++){
   const x=546+rand()*145,y=50+rand()*68,r=rand()*3+1;
   line('M'+(x-2*r)+' '+y+' q'+r+' 0 '+(2*r)+' '+r+' q'+r+' '+(-r*2)+' '+r*2+' '+(-r*1.7),'#1a4348',1.2);
 }
 for(let i=0;i<70;i++){
   const x=500+rand()*630,y=rand()*233;
   glow(x,y,rand()*8+2,'#efda7777');ellipse(x,y,rand()*1.75+.6,.8,'#ffecab',-rand());
 }
 ctx.fillStyle=grad(ctx.createLinearGradient(0,0,716,0),[[0,'#081827'],[.3,'#0b1c2bfa'],[.56,'#0d2533ed'],[.8,'#0e2a3a8a'],[1,'#11304400']]);ctx.fillRect(0,0,1140,235);
})();
