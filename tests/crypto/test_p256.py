"""P-256 keys and ECDSA signatures for modules (probe.holo.ec.P256), checked against the JDK's own EC code."""
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "shim/conv/src/main/java/probe/holo/ec/P256.java"

HARNESS = r'''
import java.math.BigInteger;
import java.security.*;
import java.security.interfaces.ECPublicKey;
import java.security.spec.*;
import probe.holo.ec.P256;

public class Harness {
    public static void main(String[] a) throws Exception {
        SecureRandom rnd = new SecureRandom();
        KeyFactory kf = KeyFactory.getInstance("EC");
        // 1. Our keys and signatures, checked by the JDK.
        for (int i = 0; i < 25; i++) {
            byte[] seed = new byte[40]; rnd.nextBytes(seed);
            BigInteger d = P256.privateFromSeed(seed);
            byte[] spki = P256.publicKeyX509(P256.publicPoint(d));
            PublicKey pub = kf.generatePublic(new X509EncodedKeySpec(spki));
            byte[] msg = new byte[i * 7]; rnd.nextBytes(msg);
            byte[] kseed = new byte[40]; rnd.nextBytes(kseed);
            byte[] sig = P256.signSha256(d, msg, kseed);
            Signature v = Signature.getInstance("SHA256withECDSA");
            v.initVerify(pub); v.update(msg);
            if (!v.verify(sig)) throw new AssertionError("JDK rejected our signature " + i);
            msg = msg.length > 0 ? msg : new byte[1];
            msg[0] ^= 1;
            v.initVerify(pub); v.update(msg);
            if (v.verify(sig)) throw new AssertionError("JDK accepted our signature on changed data " + i);
        }
        // 2. The JDK's keys and signatures, checked by ours.
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        for (int i = 0; i < 10; i++) {
            KeyPair kp = g.generateKeyPair();
            ECPoint w = ((ECPublicKey) kp.getPublic()).getW();
            BigInteger[] q = {w.getAffineX(), w.getAffineY()};
            if (!java.util.Arrays.equals(P256.publicKeyX509(q), kp.getPublic().getEncoded())) throw new AssertionError("encoding differs " + i);
            byte[] msg = ("message " + i).getBytes("UTF-8");
            Signature s = Signature.getInstance("SHA256withECDSA");
            s.initSign(kp.getPrivate()); s.update(msg);
            byte[] sig = s.sign();
            if (!P256.verifySha256(q, msg, sig)) throw new AssertionError("we rejected the JDK's signature " + i);
            if (P256.verifySha256(q, "other".getBytes("UTF-8"), sig)) throw new AssertionError("we accepted a signature on other data " + i);
        }
        // 3. Fixed point: the public point of private key 1 is the curve's base point.
        BigInteger[] one = P256.publicPoint(BigInteger.ONE);
        if (!one[0].toString(16).equals("6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296")) throw new AssertionError("base point x");
        System.out.println("P256 OK");
    }
}
'''


class P256Test(unittest.TestCase):
    def test_agrees_with_the_jdk(self):
        base = Path(tempfile.mkdtemp())
        try:
            (base / "Harness.java").write_text(HARNESS)
            subprocess.run(["javac", "-d", str(base), str(SRC), str(base / "Harness.java")], check=True, capture_output=True, text=True)
            r = subprocess.run(["java", "-cp", str(base), "Harness"], capture_output=True, text=True, timeout=300)
            self.assertEqual(r.returncode, 0, r.stderr[-2000:])
            self.assertIn("P256 OK", r.stdout)
        finally:
            shutil.rmtree(base, ignore_errors=True)


if __name__ == "__main__":
    unittest.main()
