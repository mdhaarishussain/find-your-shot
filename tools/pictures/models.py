"""Answers for the three models when Picks.java asks. Needs onnxruntime and numpy."""
import sys,struct,numpy as np,onnxruntime as ort
S=[ort.InferenceSession(f'models/{n}.onnx') for n in ('crop','things','rating')]
i,o=sys.stdin.buffer,sys.stdout.buffer
def ints(n):
    b=i.read(4*n); return struct.unpack(f'>{n}i',b) if len(b)==4*n else None
def arr():
    s=ints(ints(1)[0]); n=int(np.prod(s)); return np.frombuffer(i.read(4*n),'>f4').astype('f4').reshape(s)
while True:
    k=ints(1)
    if k is None: break
    k=k[0]; a=[arr() for _ in range(2 if k==0 else 1)]; s=S[k]
    r=s.run(None,{x.name:v for x,v in zip(s.get_inputs(),a)})[0].astype('>f4').ravel(); o.write(struct.pack('>i',r.size)); o.write(r.tobytes()); o.flush()
