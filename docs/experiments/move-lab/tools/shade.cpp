// Orthographic z-buffer for projected Blender quads. Sample the nearest texel.
// Render into a caller-owned RGBA frame. No model or source image is exported.
#include <algorithm>
#include <cmath>
#include <vector>
using namespace std;

extern "C" void shade(int size, unsigned char* frame, int faces, const float* verts,
                      int w, int h, const float* pixels) {
    vector<float> depth(size*size,-1e8f);
    for(int face=0;face<faces;face++){
        auto a=verts+face*20;
        auto b=a+5;
        auto d=a+15;
        float ux=b[0]-a[0],uy=b[1]-a[1],uz=b[2]-a[2];
        float vx=d[0]-a[0],vy=d[1]-a[1],vz=d[2]-a[2];
        float det=ux*vy-uy*vx;
        if(abs(det)<.001f) continue;
        float nx=uy*vz-uz*vy,ny=uz*vx-ux*vz;
        float light=.81f+.31f*max(0.f,(-.36f*nx-.76f*ny+.54f*det)*copysign(1.f,det)
                                   /sqrt(nx*nx+ny*ny+det*det));
        int x0=max(0,int(floor(a[0]+min(0.f,ux)+min(0.f,vx))));
        int y0=max(0,int(floor(a[1]+min(0.f,uy)+min(0.f,vy))));
        int x1=min(size,int(ceil(a[0]+max(0.f,ux)+max(0.f,vx))));
        int y1=min(size,int(ceil(a[1]+max(0.f,uy)+max(0.f,vy))));
        for(int y=y0;y<y1;y++) for(int x=x0;x<x1;x++){
            float rx=x+.5f-a[0],ry=y+.5f-a[1];
            float s=(rx*vy-ry*vx)/det,t=(ux*ry-uy*rx)/det;
            if(s<0||s>1||t<0||t>1)continue;
            int i=y*size+x;
            float z=a[2]+uz*s+vz*t;
            if(z<depth[i])continue;
            int u=int(floor(w*(a[3]+s*(b[3]-a[3])+t*(d[3]-a[3]))));
            int v=int(floor(h*(a[4]+s*(b[4]-a[4])+t*(d[4]-a[4]))));
            auto color=pixels+4*(((v%h+h)%h)*w+(u%w+w)%w);
            if(color[3]<.45f) continue;
            depth[i]=z;
            for(int k=0;k<3;k++) frame[4*i+k]=clamp(int(color[k]*255*light+.5f),0,255);
            frame[4*i+3]=255;
        }
    }
}
