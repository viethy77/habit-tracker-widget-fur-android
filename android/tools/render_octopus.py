# Erzeugt den Oktopus der Startseite: python3 render_octopus.py ziel.png  (braucht numpy, scipy, pillow)
import numpy as np, sys
from scipy.ndimage import gaussian_filter, map_coordinates, zoom
from PIL import Image
N=1400; rng=np.random.default_rng(7)
Z=np.full((N,N),-1e9); C=np.zeros((N,N,3)); GLOSS=np.full((N,N),.35)
def noise(scale,seed):
    r=np.random.default_rng(seed).random((N//scale+3,N//scale+3))
    return zoom(r,scale,order=3)[:N,:N]
n1,n2,n3=noise(70,1),noise(24,2),noise(9,3)
def stamp(cx,cy,cz,rx,ry,col,rz=None,gloss=None):
    rz=rz or min(rx,ry)
    x0,x1=max(0,int(cx-rx-1)),min(N,int(cx+rx+2)); y0,y1=max(0,int(cy-ry-1)),min(N,int(cy+ry+2))
    if x1<=x0 or y1<=y0: return
    yy,xx=np.mgrid[y0:y1,x0:x1]
    q=1-((xx-cx)/rx)**2-((yy-cy)/ry)**2
    z=cz+rz*np.sqrt(np.clip(q,0,None))
    m=(q>0)&(z>Z[y0:y1,x0:x1])
    Z[y0:y1,x0:x1][m]=z[m]; C[y0:y1,x0:x1][m]=col
    if gloss is not None: GLOSS[y0:y1,x0:x1][m]=gloss
def catmull(p,n):
    p=np.array([p[0]]+p+[p[-1]],float); out=[]
    for i in range(1,len(p)-2):
        for t in np.linspace(0,1,n,endpoint=False):
            a,b,c,d=p[i-1],p[i],p[i+1],p[i+2]
            out.append(.5*((2*b)+(-a+c)*t+(2*a-5*b+4*c-d)*t*t+(-a+3*b-3*c+d)*t**3))
    return np.array(out+[p[-2]])
SKIN=np.array([178,66,42.]); DARK=np.array([128,38,30.]); BELLY=np.array([236,176,148.])
def arm(pts,w0,side,base=SKIN):
    path=catmull(pts,260); L=len(path)
    seg=np.r_[0,np.cumsum(np.hypot(*np.diff(path[:,:2],axis=0).T))]
    wid=lambda s:w0*(1-s/seg[-1])**1.05+5
    s=0
    while s<seg[-1]:
        x,y,z=[np.interp(s,seg,path[:,k]) for k in range(3)]; r=wid(s)
        stamp(x,y,z,r,r,base); s+=max(1.5,r*.12)
    # zwei Reihen Saugnäpfe an der hellen Unterseite
    s=55; k=0
    while s<seg[-1]-14:
        x,y,z=[np.interp(s,seg,path[:,j]) for j in range(3)]; r=wid(s)
        a=np.array([np.interp(s+4,seg,path[:,j])-np.interp(s-4,seg,path[:,j]) for j in (0,1)])
        a/=np.linalg.norm(a)+1e-9; nrm=np.array([-a[1],a[0]])*side
        off=nrm*r*(.62 if k%2 else .36); sr=r*.27
        px,py=x+off[0],y+off[1]; top=z+r*(.80 if k%2 else .93)
        stamp(px,py,top-sr*.35,sr*1.15,sr*1.15,BELLY,rz=sr*.75,gloss=.5)
        stamp(px,py,top+sr*.22,sr*.48,sr*.48,BELLY*.62,rz=sr*.2)
        s+=sr*1.55; k+=1
# x, y, Tiefe. Hintere Arme liegen tiefer und sind dunkler.
back=SKIN*.72
arm([(600,760,-60),(420,700,-90),(250,640,-80),(130,700,-70),(120,840,-60),(210,860,-40),(235,790,-30)],78,-1,back)
arm([(800,760,-60),(980,690,-90),(1150,610,-80),(1270,680,-70),(1290,800,-60),(1210,840,-40),(1170,780,-30)],78,1,back)
arm([(640,800,-30),(520,900,-20),(380,930,0),(200,970,10),(90,1070,20),(110,1180,30),(210,1170,40),(215,1090,50)],100,-1)
arm([(760,800,-30),(900,890,-10),(1040,900,0),(1190,960,10),(1310,1060,20),(1290,1180,30),(1180,1180,40),(1180,1095,50)],100,1)
arm([(660,820,10),(610,960,40),(470,1070,60),(380,1180,60),(400,1300,50),(510,1310,50),(520,1225,60)],105,1)
arm([(740,820,10),(790,970,50),(920,1050,80),(990,1180,80),(940,1290,70),(840,1280,70),(855,1200,80)],105,-1)
arm([(680,840,30),(700,980,90),(640,1110,120),(660,1230,110),(750,1250,100),(770,1180,110)],88,1)
arm([(620,800,-40),(500,780,-30),(330,800,-20),(270,900,0),(320,990,10),(390,950,20)],72,1,SKIN*.85)
# Mantel (leicht geneigt) und Kopf
for t in np.linspace(0,1,70):
    x=790-90*t; y=300+340*t
    r=255-40*t-95*max(0,t-.45)
    stamp(x,y,-20+70*t,r,r*.98,SKIN,rz=r*.85)
stamp(700,730,40,215,150,SKIN,rz=170)
stamp(700,810,30,190,110,SKIN,rz=130)
EYES=[(548,660),(858,668)]
for ex,ey in EYES:
    stamp(ex,ey,140,108,94,SKIN*.96,rz=95)
h=gaussian_filter(np.where(Z<-1e8,-200,Z),4)
mask=Z>-1e8
# Hautflecken und Papillen
mott=np.clip((n1-.5)*2.2+(n2-.5)*1.4,-1,1)
skin=mask&(C[...,1]<100)
C=np.where((skin&(mott>0))[...,None],C*(1-.55*mott[...,None])+DARK*.55*mott[...,None],C)
C=np.where((skin&(mott<0))[...,None],C*(1+.35*mott[...,None])+np.array([230,132,82.])*(-.35*mott[...,None]),C)
speck=(noise(5,11)>.76)&skin; C[speck]*=.78
pale=(noise(13,12)>.79)&skin; C[pale]=C[pale]*.6+np.array([238,170,130.])*.4
bump=np.zeros((N,N))
for _ in range(1500):
    x,y=rng.integers(0,N,2)
    if not skin[y,x]: continue
    r=rng.uniform(3,9); x0,y0=max(0,int(x-r)),max(0,int(y-r))
    yy,xx=np.mgrid[y0:min(N,int(y+r)+1),x0:min(N,int(x+r)+1)]
    q=np.clip(1-((xx-x)**2+(yy-y)**2)/r**2,0,None)
    bump[yy,xx]=np.maximum(bump[yy,xx],q*r*.55)
h=h+gaussian_filter(bump,1.2)+(n3-.5)*3*skin
# Augen: Lidwulst, goldene Iris, waagerechte Pupille
yy,xx=np.mgrid[0:N,0:N]; wet=np.zeros((N,N))
for i,(ex,ey) in enumerate(EYES):
    d=np.hypot((xx-ex)/66,(yy-ey-4)/52)
    lid=np.exp(-((d-1.14)/.17)**2); h+=lid*20
    C[d<1.16]=C[d<1.16]*.6+DARK*.4
    iris=d<1
    gold=np.array([214,160,62.])*(1-d[...,None]*.55)+np.array([90,45,10.])*(d[...,None]*.25)
    gold=gold*(.82+.36*noise(4,20+i))[...,None]
    C[iris]=gold[iris]; GLOSS[iris]=1
    h[iris]=(h[ey,ex]-6+30*np.sqrt(np.clip(1-d**2,0,None)))[iris]
    pup=(np.abs((xx-ex)/50)**4+np.abs((yy-ey-5)/(13+3*np.cos((xx-ex)/16)))**2)<1
    C[pup]=(14,8,6)
    top=iris&((yy-ey+4)<-30+((xx-ex)/14)**2); C[top]=C[top]*.45
    for dx,dy,r in ((-24,-16,11),(16,18,4.5)):
        wet+=np.clip(1.4-np.hypot(xx-ex-dx,yy-ey-dy)/r,0,1)
gy,gx=np.gradient(h)
nr=np.dstack([-gx,-gy,np.ones((N,N))*1.15]); nr/=np.linalg.norm(nr,axis=2,keepdims=True)
def unit(v): v=np.array(v,float); return v/np.linalg.norm(v)
key=unit((-.55,-.7,.6)); fill=unit((.8,.1,.4))
dif=np.clip(nr@key,0,1); fl=np.clip(nr@fill,0,1)
hv=unit(key+np.array([0,0,1])); spec=np.clip(nr@hv,0,1)**38
ao=np.clip(1-np.clip(gaussian_filter(h,28)-h,0,None)/95,.42,1)
rim=np.clip(1-nr[...,2],0,1)**2.4
col=C*(.34+.82*dif[...,None]+.16*fl[...,None]*np.array([.7,.85,1]))*ao[...,None]
# Licht scheint durch die Haut
col+=C*np.clip(.5-dif,0,None)[...,None]*np.array([.22,.04,0])
col+=rim[...,None]*np.array([95,62,70.])*(.4+fl[...,None])
col+=(spec*GLOSS*(.55+.9*n3))[...,None]*np.array([255,238,225.])*.85
col+=wet[...,None]*255
a=gaussian_filter(mask.astype(float),.8)
img=Image.fromarray(np.dstack([np.clip(col,0,255),a*255]).astype(np.uint8),'RGBA')
img=img.crop(img.getbbox()); w,hh=img.size; side=max(w,hh)
sq=Image.new('RGBA',(side,side)); sq.paste(img,((side-w)//2,(side-hh)//2))
sq.resize((640,640),Image.LANCZOS).save(sys.argv[1])
