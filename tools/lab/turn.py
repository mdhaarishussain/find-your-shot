"""Turns the test phone in the emulator's own room to whatever /tmp/pose.json says (degrees right and down), the way a hand would."""
import json, os, subprocess, sys, tempfile, time

home = os.path.join(os.environ["ANDROID_HOME"], "emulator", "lib"); out = tempfile.mkdtemp(); sys.path.insert(0, out)
subprocess.run([sys.executable, "-m", "grpc_tools.protoc", f"-I{home}", f"--python_out={out}", f"--grpc_python_out={out}", os.path.join(home, "emulator_controller.proto")], check=True)
import grpc                                                              # noqa: E402
import emulator_controller_pb2 as pb                                     # noqa: E402
import emulator_controller_pb2_grpc as rpc                               # noqa: E402

phone = rpc.EmulatorControllerStub(grpc.insecure_channel("localhost:8554")); TURN = pb.PhysicalModelValue.PhysicalType.Value("ROTATION")
for k in range(60):
    try: first = list(phone.getPhysicalModel(pb.PhysicalModelValue(target=TURN), timeout=5).value.data); break
    except grpc.RpcError as e: print("waiting for the phone", e.code(), flush=True); time.sleep(3)
print("held at", first, flush=True); now = {"right": 0.0, "down": 0.0}; sent = None
while True:
    try: want = json.load(open("/tmp/pose.json"))
    except Exception: want = now
    for n in now: now[n] = want[n] if want.get("jump") else now[n] + max(-1.5, min(1.5, want[n] - now[n]))
    to = [first[0] - now["down"], first[1] - now["right"], first[2]]
    if to != sent: phone.setPhysicalModel(pb.PhysicalModelValue(target=TURN, value=pb.ParameterValue(data=to)), timeout=5); sent = to
    time.sleep(.04)
