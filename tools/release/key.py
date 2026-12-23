"""Makes the app's signing key from one secret phrase, always the same key for the same phrase.

Android only installs an update that is signed with the same key as the app it replaces. The phrase is the one thing to keep:
it is a secret in the repository's settings and a line in the owner's password manager, and there is no key file to lose.

usage: SIGNING_PHRASE=... KEY_PASSWORD=... python key.py out.p12     (prints the certificate's SHA-256)
"""
import datetime, hashlib, os, sys
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives.serialization import pkcs12
from cryptography.x509.oid import NameOID

ORDER = 0xFFFFFFFF00000000FFFFFFFFFFFFFFFFBCE6FAADA7179E84F3B9CAC2FC632551      # of the curve P-256
phrase = " ".join(os.environ.get("SIGNING_PHRASE", "").split())
if len(phrase) < 24: sys.exit("The secret SIGNING_PHRASE is missing or shorter than 24 characters. See .github/RELEASING.md.")
seed = hashlib.scrypt(phrase.encode(), salt=b"find-your-shot signing key 1", n=2 ** 17, r=8, p=1, maxmem=2 ** 28, dklen=48)
key = ec.derive_private_key(int.from_bytes(seed, "big") % (ORDER - 1) + 1, ec.SECP256R1())
name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, "Find Your Shot")]); day = datetime.datetime(2026, 12, 23)
cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name).public_key(key.public_key()).serial_number(1)
        .not_valid_before(day).not_valid_after(day.replace(year=2076)).sign(key, hashes.SHA256(), ecdsa_deterministic=True))
with open(sys.argv[1], "wb") as f:
    f.write(pkcs12.serialize_key_and_certificates(b"app", key, cert, None, serialization.BestAvailableEncryption(os.environ["KEY_PASSWORD"].encode())))
print(cert.fingerprint(hashes.SHA256()).hex())
