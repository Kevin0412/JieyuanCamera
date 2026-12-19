"""Regress pointwise grading coefficients. Inputs are numeric samples from extract.cpp."""
import torch as t, numpy as np, sys, pathlib
from torch import nn
t.manual_seed(83)
t.set_num_threads(3)
mode=sys.argv[1]
data=t.from_numpy(np.fromfile('lab/'+('detail' if mode in ['detail','lite','garden','fold1','fold2'] else 'train')+'.bin',dtype='float32').reshape(-1,12))
ids=data[:,0]
rgb=data[:,1:4]/255
xy=data[:,4:6]*2-1
r2=xy.square().sum(1)
y=rgb@t.tensor([.299,.587,.114])
b=data[:,6:9]/255
diff=(rgb[:,0]-rgb[:,1]);cool=rgb[:,2]-rgb[:,1]
X=t.stack([y*2-1,diff*3,cool*3,r2-.6,xy[:,0].square()*xy[:,1].square(),*( (b-y[:,None]).T*2 )],1)
if mode=='base':X[:,3:]=0
Y=data[:,9:12]/127.5-1
train=t.where(ids<6835)[0]
if mode=='garden':train=t.arange(len(ids))
if mode=='fold1':train=t.where(ids>=6832)[0]
if mode=='fold2':train=t.where((ids<6832)|(ids>=6835))[0]
width=12 if mode=='lite' else 16
m=nn.Sequential(nn.Linear(8,width),nn.Tanh(),nn.Linear(width,width),nn.Tanh(),nn.Linear(width,width),nn.Tanh(),nn.Linear(width,3))
opt=t.optim.AdamW(m.parameters(),lr=.014,weight_decay=.001)
steps=4200 if mode=='base' else (13500 if mode in ['detail','lite','garden','fold1','fold2'] else 8500)
for i in range(steps):
 if i in [steps*2//3,steps*9//10]:
  opt.param_groups[0]['lr']*=.3
 ind=train[t.randint(len(train),(2048,))]
 d=m(X[ind])-Y[ind]
 loss=t.sqrt(d*d+.001).mean()
 opt.zero_grad();loss.backward();opt.step()
 if i%1500==0: print(i,round(loss.item()*127.5,2),flush=True)
with t.no_grad():
 pred=m(X).clamp(-1,1)
 for k in ids.unique():
  err=(pred[ids==k]-Y[ids==k])*127.5
  print(k.item(),round(err.abs().mean().item(),2),err.mean(0).numpy().round(1))
path=pathlib.Path('shader/'+mode+'.glsl')
def vec(x):return ','.join('%.8f'%f for f in x.flatten())
with path.open('w') as f:
 print('vec3 grade(vec4 a0,vec4 a1){',file=f)
 for layer in range(4):
  W,B=[p.detach().numpy() for p in m[layer*2].parameters()]
  rows,cols=W.shape
  for j in range(0,rows,4):
   size=min(4,rows-j)
   expr=f'vec{size}('+vec(B[j:j+4])+')'
   for k in range(0,cols,4):
    expr+=f'\n+mat4x{size}('+vec(W[j:j+4,k:k+4].T)+')*'+chr(97+layer)+str(k//4)
   if size==4:print(f'vec4 {chr(98+layer)}{j//4}=tanh({expr});',file=f)
   else:print('return .5+.5*('+expr+');\n}',file=f)
