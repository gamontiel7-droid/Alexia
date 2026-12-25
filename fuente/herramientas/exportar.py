# Convierte los modelos de openWakeWord a un archivo simple que lee la app.
import onnx,struct,numpy as np,sys
from onnx import numpy_helper as nh, helper
D='/tmp/n/oww/package/models/'
out=open('assets/oido.bin','wb')
def I(*v): out.write(struct.pack('>%di'%len(v),*v))
def F(a): out.write(np.asarray(a,dtype='>f4').tobytes())
m=onnx.load(D+'melspectrogram.onnx').graph
w={i.name:nh.to_array(i) for i in m.initializer}
re=w['0.stft.conv_real.weight'][:,0]; im=w['0.stft.conv_imag.weight'][:,0]; mel=w['1.melW']
win=re[0]; n=np.arange(512); k=np.arange(257)[:,None]
print('error DFT',abs(re-np.cos(2*np.pi*k*n/512)*win).max(),abs(abs(im)-abs(np.sin(2*np.pi*k*n/512)*win)).max())
print('clip',{a:v for a,v in w.items() if v.size==1})
F(win);F(mel)
g=onnx.load(D+'embedding_model.onnx').graph
w={i.name:nh.to_array(i) for i in g.initializer}
L=[]
for x in g.node:
    a={y.name:helper.get_attribute_value(y) for y in x.attribute}
    if x.op_type=='Conv':
        W=w[x.input[1]]; B=w[x.input[2]] if len(x.input)>2 else np.zeros(W.shape[0],'f4')
        p=a.get('pads',[0,0,0,0]); L.append(['C',W,B,p,False])
    elif x.op_type=='LeakyRelu': L[-1][4]=True; assert abs(a['alpha']-.2)<1e-6
    elif x.op_type=='Max': c=float(w[x.input[1]].ravel()[0]); L[-1].append(c)
    elif x.op_type=='MaxPool': L.append(['P',a['kernel_shape'],a['strides'],a.get('pads')])
I(len(L))
for l in L:
    if l[0]=='C':
        W=l[1]; print('conv',W.shape,l[3],l[4],l[5:]); assert l[3][0]==0 and l[3][2]==0
        I(0,W.shape[0],W.shape[1],W.shape[2],W.shape[3],l[3][1],1 if l[4] else 0); F([l[5] if l[4] else 0]); F(W); F(l[2])
    else: print('pool',l[1:]); I(1,*l[1],*l[2])
g=onnx.load(D+'alexa_v0.1.onnx').graph
w={i.name:nh.to_array(i) for i in g.initializer}
for i in (1,3,5): F(w['%d.weight'%i]); F(w['%d.bias'%i])
out.close()
