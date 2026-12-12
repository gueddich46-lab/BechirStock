import sys,time
import numpy as np
import onnxruntime as ort
size=int(sys.argv[2]); s=ort.SessionOptions(); s.intra_op_num_threads=2; s.inter_op_num_threads=1;s.enable_cpu_mem_arena=False;s.enable_mem_pattern=False
m=ort.InferenceSession(sys.argv[1],s,providers=['CPUExecutionProvider'])
assert m.get_inputs()[0].name=='input_image' and m.get_inputs()[0].shape==[1,3,size,size]
assert m.get_outputs()[0].name=='output_image'
# Synthetic image: a colored square on a different background. Not an accuracy benchmark.
img=np.full((size,size,3),0.85,dtype=np.float32);img[size//5:4*size//5,size//4:3*size//4]=[.15,.45,.23]
x=((img-np.array([.485,.456,.406],np.float32))/np.array([.229,.224,.225],np.float32)).transpose(2,0,1)[None].copy()
t=time.monotonic(); y=m.run(['output_image'],{'input_image':x})[0]
assert y.shape==(1,1,size,size) and np.isfinite(y).all() and np.ptp(y)>1e-4
print('PASS_REAL_BIREFNET_CPU',y.shape,'logits range',float(y.min()),float(y.max()),'seconds',round(time.monotonic()-t,2),flush=True)
