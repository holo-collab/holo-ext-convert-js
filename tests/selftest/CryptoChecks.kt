package selftest

import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val ABC2 = "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq"

private fun digest(alg: String, data: ByteArray): String = hex(MessageDigest.getInstance(alg).digest(data))

fun cryptoChecks(c: Checks) {
    val abc = "abc".toByteArray()
    val empty = ByteArray(0)
    // MessageDigest: FIPS 180 / RFC 1321 vectors
    c.check("MD5 empty") { expect("md5", "d41d8cd98f00b204e9800998ecf8427e", digest("MD5", empty)) }
    c.check("MD5 abc") { expect("md5", "900150983cd24fb0d6963f7d28e17f72", digest("MD5", abc)) }
    c.check("MD5 message digest") { expect("md5", "f96b697d7cb7938d525a2f31aaf161d0", digest("MD5", "message digest".toByteArray())) }
    c.check("MD5 80 digits (two blocks)") {
        expect("md5", "57edf4a22be3c955ac49da2e2107b67a", digest("MD5", "1234567890".repeat(8).toByteArray()))
    }
    c.check("SHA-1 empty") { expect("sha1", "da39a3ee5e6b4b0d3255bfef95601890afd80709", digest("SHA-1", empty)) }
    c.check("SHA-1 abc") { expect("sha1", "a9993e364706816aba3e25717850c26c9cd0d89d", digest("SHA-1", abc)) }
    c.check("SHA-1 two blocks") { expect("sha1", "84983e441c3bd26ebaae4aa1f95129e5e54670f1", digest("SHA-1", ABC2.toByteArray())) }
    c.check("SHA-256 empty") { expect("sha256", "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", digest("SHA-256", empty)) }
    c.check("SHA-256 abc") { expect("sha256", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", digest("SHA-256", abc)) }
    c.check("SHA-256 two blocks") { expect("sha256", "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1", digest("SHA-256", ABC2.toByteArray())) }
    c.check("SHA-224 abc") { expect("sha224", "23097d223405d8228642a477bda255b32aadbce4bda0b3f7e36c9da7", digest("SHA-224", abc)) }
    c.check("SHA-512 abc") {
        expect("sha512", "ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f", digest("SHA-512", abc))
    }
    c.check("SHA-512 empty") {
        expect("sha512", "cf83e1357eefb8bdf1542850d66d8007d620e4050b5715dc83f4a921d36ce9ce47d0d13c5d85f2b0ff8318d2877eec2f63b931bd47417a81a538327af927da3e", digest("SHA-512", empty))
    }
    c.check("SHA-512 two blocks") {
        val m = "abcdefghbcdefghicdefghijdefghijkefghijklfghijklmghijklmnhijklmnoijklmnopjklmnopqklmnopqrlmnopqrsmnopqrstnopqrstu"
        expect("sha512", "8e959b75dae313da8cf4f72814fc143f8f7779c6eb9f7fa17299aeadb6889018501d289e4900f7e4331b99dec4b5433ac7d329eeb6dd26545e96e55b874be909", digest("SHA-512", m.toByteArray()))
    }
    c.check("SHA-384 abc") {
        expect("sha384", "cb00753f45a35e8bb5a03d699ac65007272c32ab0eded1631a8b605a43ff5bed8086072ba1e7cc2358baeca134c825a7", digest("SHA-384", abc))
    }
    c.check("MessageDigest pieces, reset, length") {
        val md = MessageDigest.getInstance("SHA-256")
        md.update("a".toByteArray()); md.update("bc".toByteArray(), 0, 2)
        expect("pieces", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hex(md.digest()))
        md.update(abc); md.reset()
        expect("reset", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hex(md.digest(abc)))
        expect("length", "32", md.digestLength.toString())
        expect("name", "SHA-256", md.algorithm)
    }
    c.check("MessageDigest 1000 bytes in odd pieces") {
        val data = ByteArray(1000) { (it * 7 + 3).toByte() }
        val md = MessageDigest.getInstance("SHA-1")
        var i = 0; var step = 1
        while (i < data.size) { val n = minOf(step, data.size - i); md.update(data, i, n); i += n; step += 3 }
        expect("pieces vs one go", hex(MessageDigest.getInstance("SHA-1").digest(data)), hex(md.digest()))
    }
    c.check("MessageDigest unknown name") {
        try { MessageDigest.getInstance("NOPE"); throw AssertionError("no exception") } catch (e: java.security.NoSuchAlgorithmException) {}
    }
    // HMAC: RFC 2202 and RFC 4231 case 1
    fun hmac(alg: String, key: ByteArray, data: ByteArray): String { val m = Mac.getInstance(alg); m.init(SecretKeySpec(key, alg)); return hex(m.doFinal(data)) }
    val hi = "Hi There".toByteArray()
    c.check("HmacMD5 RFC2202 1") { expect("hmac", "9294727a3638bb1c13f48ef8158bfc9d", hmac("HmacMD5", ByteArray(16) { 0x0b }, hi)) }
    c.check("HmacSHA1 RFC2202 1") { expect("hmac", "b617318655057264e28bc0b6fb378c8ef146be00", hmac("HmacSHA1", ByteArray(20) { 0x0b }, hi)) }
    c.check("HmacSHA256 RFC4231 1") { expect("hmac", "b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7", hmac("HmacSHA256", ByteArray(20) { 0x0b }, hi)) }
    c.check("HmacSHA256 RFC4231 2") {
        expect("hmac", "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843", hmac("HmacSHA256", "Jefe".toByteArray(), "what do ya want for nothing?".toByteArray()))
    }
    c.check("HmacSHA256 long key (RFC4231 6)") {
        expect("hmac", "60e431591ee0b67f0d8a26aacbf5b77f8e0bc6213728c5140546040f0ee37f54",
            hmac("HmacSHA256", ByteArray(131) { 0xaa.toByte() }, "Test Using Larger Than Block-Size Key - Hash Key First".toByteArray()))
    }
    c.check("HmacSHA512 RFC4231 1") {
        expect("hmac", "87aa7cdea5ef619d4ff0b4241a1d6cb02379f4e2ce4ec2787ad0b30545e17cdedaa833b7d6b8a702038b274eaea3f4e4be9d914eeb61f1702e696c203a126854", hmac("HmacSHA512", ByteArray(20) { 0x0b }, hi))
    }
    // AES: FIPS 197 appendix C, SP 800-38A
    val pt = unhex("00112233445566778899aabbccddeeff")
    fun ecb(key: String, mode: Int, data: ByteArray): String {
        val ci = Cipher.getInstance("AES/ECB/NoPadding"); ci.init(mode, SecretKeySpec(unhex(key), "AES")); return hex(ci.doFinal(data))
    }
    c.check("AES-128 ECB FIPS197") { expect("aes", "69c4e0d86a7b0430d8cdb78070b4c55a", ecb("000102030405060708090a0b0c0d0e0f", Cipher.ENCRYPT_MODE, pt)) }
    c.check("AES-192 ECB FIPS197") { expect("aes", "dda97ca4864cdfe06eaf70a0ec0d7191", ecb("000102030405060708090a0b0c0d0e0f1011121314151617", Cipher.ENCRYPT_MODE, pt)) }
    c.check("AES-256 ECB FIPS197") { expect("aes", "8ea2b7ca516745bfeafc49904b496089", ecb("000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f", Cipher.ENCRYPT_MODE, pt)) }
    c.check("AES-128 ECB decrypt") { expect("aes", "00112233445566778899aabbccddeeff", ecb("000102030405060708090a0b0c0d0e0f", Cipher.DECRYPT_MODE, unhex("69c4e0d86a7b0430d8cdb78070b4c55a"))) }
    c.check("AES-256 ECB decrypt") { expect("aes", "00112233445566778899aabbccddeeff", ecb("000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f", Cipher.DECRYPT_MODE, unhex("8ea2b7ca516745bfeafc49904b496089"))) }
    val k38 = "2b7e151628aed2a6abf7158809cf4f3c"
    val p38 = "6bc1bee22e409f96e93d7e117393172aae2d8a571e03ac9c9eb76fac45af8e51"
    c.check("AES-128 CBC SP800-38A") {
        val ci = Cipher.getInstance("AES/CBC/NoPadding")
        ci.init(Cipher.ENCRYPT_MODE, SecretKeySpec(unhex(k38), "AES"), IvParameterSpec(unhex("000102030405060708090a0b0c0d0e0f")))
        expect("cbc", "7649abac8119b246cee98e9b12e9197d5086cb9b507219ee95db113a917678b2", hex(ci.doFinal(unhex(p38))))
        ci.init(Cipher.DECRYPT_MODE, SecretKeySpec(unhex(k38), "AES"), IvParameterSpec(unhex("000102030405060708090a0b0c0d0e0f")))
        expect("cbc decrypt", p38, hex(ci.doFinal(unhex("7649abac8119b246cee98e9b12e9197d5086cb9b507219ee95db113a917678b2"))))
    }
    c.check("AES-128 CTR SP800-38A") {
        val ci = Cipher.getInstance("AES/CTR/NoPadding")
        ci.init(Cipher.ENCRYPT_MODE, SecretKeySpec(unhex(k38), "AES"), IvParameterSpec(unhex("f0f1f2f3f4f5f6f7f8f9fafbfcfdfeff")))
        expect("ctr", "874d6191b620e3261bef6864990db6ce9806f66b7970fdff8617187bb9fffdff", hex(ci.doFinal(unhex(p38))))
    }
    c.check("AES CTR counter carries into upper bytes") {
        val ci = Cipher.getInstance("AES/CTR/NoPadding")
        val iv = unhex("000000000000000000000000ffffffff")
        ci.init(Cipher.ENCRYPT_MODE, SecretKeySpec(unhex(k38), "AES"), IvParameterSpec(iv))
        val a = ci.doFinal(ByteArray(48))
        val e = Cipher.getInstance("AES/ECB/NoPadding"); e.init(Cipher.ENCRYPT_MODE, SecretKeySpec(unhex(k38), "AES"))
        val want = e.doFinal(unhex("000000000000000000000000ffffffff") + unhex("00000000000000000000000100000000") + unhex("00000000000000000000000100000001"))
        expect("ctr stream", hex(want), hex(a))
    }
    c.check("AES CBC PKCS5 round trip, several lengths") {
        val key = SecretKeySpec(unhex("000102030405060708090a0b0c0d0e0f"), "AES")
        val iv = IvParameterSpec(unhex("0f0e0d0c0b0a09080706050403020100"))
        for (n in intArrayOf(0, 1, 15, 16, 17, 31, 32, 33, 100)) {
            val data = ByteArray(n) { (it * 13 + 1).toByte() }
            val e = Cipher.getInstance("AES/CBC/PKCS5Padding"); e.init(Cipher.ENCRYPT_MODE, key, iv)
            val ct = e.doFinal(data)
            expect("size $n", ((n / 16 + 1) * 16).toString(), ct.size.toString())
            val d = Cipher.getInstance("AES/CBC/PKCS5Padding"); d.init(Cipher.DECRYPT_MODE, key, iv)
            expect("round trip $n", hex(data), hex(d.doFinal(ct)))
        }
    }
    c.check("AES CBC PKCS5 known ciphertext") {
        // key 000102..0f, iv 0f0e..00, plaintext "hello holo" (10 bytes): ciphertext computed with the JDK
        val d = Cipher.getInstance("AES/CBC/PKCS5Padding")
        d.init(Cipher.DECRYPT_MODE, SecretKeySpec(unhex("000102030405060708090a0b0c0d0e0f"), "AES"), IvParameterSpec(unhex("0f0e0d0c0b0a09080706050403020100")))
        val e = Cipher.getInstance("AES/CBC/PKCS5Padding")
        e.init(Cipher.ENCRYPT_MODE, SecretKeySpec(unhex("000102030405060708090a0b0c0d0e0f"), "AES"), IvParameterSpec(unhex("0f0e0d0c0b0a09080706050403020100")))
        expect("ct", "7ff5be4b0f1ebe4421c53722ddab9947", hex(e.doFinal("hello holo".toByteArray())))
    }
    c.check("AES CBC streaming update + doFinal equals one doFinal") {
        val key = SecretKeySpec(unhex("000102030405060708090a0b0c0d0e0f"), "AES")
        val iv = IvParameterSpec(unhex("0f0e0d0c0b0a09080706050403020100"))
        val data = ByteArray(70) { it.toByte() }
        val e = Cipher.getInstance("AES/CBC/PKCS5Padding"); e.init(Cipher.ENCRYPT_MODE, key, iv)
        val whole = e.doFinal(data)
        e.init(Cipher.ENCRYPT_MODE, key, iv)
        val bo = java.io.ByteArrayOutputStream()
        bo.write(e.update(data, 0, 5) ?: ByteArray(0)); bo.write(e.update(data, 5, 40) ?: ByteArray(0)); bo.write(e.doFinal(data, 45, 25))
        expect("stream", hex(whole), hex(bo.toByteArray()))
        val d = Cipher.getInstance("AES/CBC/PKCS5Padding"); d.init(Cipher.DECRYPT_MODE, key, iv)
        val bo2 = java.io.ByteArrayOutputStream()
        bo2.write(d.update(whole, 0, 16) ?: ByteArray(0)); bo2.write(d.update(whole, 16, 32) ?: ByteArray(0)); bo2.write(d.doFinal(whole, 48, whole.size - 48))
        expect("stream decrypt", hex(data), hex(bo2.toByteArray()))
    }
    c.check("AES CBC wrong padding is refused") {
        val d = Cipher.getInstance("AES/CBC/PKCS5Padding")
        d.init(Cipher.DECRYPT_MODE, SecretKeySpec(unhex("000102030405060708090a0b0c0d0e0f"), "AES"), IvParameterSpec(ByteArray(16)))
        try { d.doFinal(ByteArray(16) { 1 }); throw AssertionError("no exception") } catch (e: javax.crypto.BadPaddingException) {}
    }
    c.check("AES default transformation is ECB with PKCS5 padding") {
        val e = Cipher.getInstance("AES"); e.init(Cipher.ENCRYPT_MODE, SecretKeySpec(unhex("000102030405060708090a0b0c0d0e0f"), "AES"))
        expect("size", "32", e.doFinal(pt).size.toString())
        expect("first block", "69c4e0d86a7b0430d8cdb78070b4c55a", hex(e.doFinal(pt)).substring(0, 32))
    }
    // GCM: McGrew and Viega test cases 1, 2 and 4
    fun gcm(mode: Int, key: String, iv: String, aad: String, data: String): String {
        val ci = Cipher.getInstance("AES/GCM/NoPadding")
        ci.init(mode, SecretKeySpec(unhex(key), "AES"), GCMParameterSpec(128, unhex(iv)))
        if (aad.isNotEmpty()) ci.updateAAD(unhex(aad))
        return hex(ci.doFinal(unhex(data)))
    }
    c.check("AES-GCM test case 1 (empty)") { expect("gcm", "58e2fccefa7e3061367f1d57a4e7455a", gcm(Cipher.ENCRYPT_MODE, "00000000000000000000000000000000", "000000000000000000000000", "", "")) }
    c.check("AES-GCM test case 2") {
        expect("gcm", "0388dace60b6a392f328c2b971b2fe78ab6e47d42cec13bdf53a67b21257bddf", gcm(Cipher.ENCRYPT_MODE, "00000000000000000000000000000000", "000000000000000000000000", "", "00000000000000000000000000000000"))
    }
    val k4 = "feffe9928665731c6d6a8f9467308308"
    val iv4 = "cafebabefacedbaddecaf888"
    val p4 = "d9313225f88406e5a55909c5aff5269a86a7a9531534f7da2e4c303d8a318a721c3c0c95956809532fcf0e2449a6b525b16aedf5aa0de657ba637b39"
    val a4 = "feedfacedeadbeeffeedfacedeadbeefabaddad2"
    val c4 = "42831ec2217774244b7221b784d0d49ce3aa212f2c02a4e035c17e2329aca12e21d514b25466931c7d8f6a5aac84aa051ba30b396a0aac973d58e091" + "5bc94fbc3221a5db94fae95ae7121a47"
    c.check("AES-GCM test case 4 (AAD, 60 bytes) encrypt") { expect("gcm", c4, gcm(Cipher.ENCRYPT_MODE, k4, iv4, a4, p4)) }
    c.check("AES-GCM test case 4 decrypt") { expect("gcm", p4, gcm(Cipher.DECRYPT_MODE, k4, iv4, a4, c4)) }
    c.check("AES-GCM 60-byte IV (hashed counter block, value from an independent library)") {
        val iv6 = "9313225df88406e555909c5aff5269aa6a7a9538534f7da1e4c303d2a318a728c3c0c95156809539fcf0e2429a6b525416aedbf5a0de6a57a637b39b"
        expect("gcm", "8ce24998625615b603a033aca13fb894be9112a5c3a211a8ba262a3cca7e2ca701e4a9a4fba43c90ccdcb281d48c7c6fd62875d2aca417034c34aee5619cc5aefffe0bfa462af43c1699d050", gcm(Cipher.ENCRYPT_MODE, k4, iv6, a4, p4))
    }
    c.check("AES-GCM tampered tag is refused") {
        val bad = c4.substring(0, c4.length - 2) + "00"
        try { gcm(Cipher.DECRYPT_MODE, k4, iv4, a4, bad); throw AssertionError("no exception") } catch (e: java.security.GeneralSecurityException) {}
    }
    c.check("AES-GCM 96-bit tag") {
        val ci = Cipher.getInstance("AES/GCM/NoPadding")
        ci.init(Cipher.ENCRYPT_MODE, SecretKeySpec(unhex(k4), "AES"), GCMParameterSpec(96, unhex(iv4)))
        ci.updateAAD(unhex(a4))
        expect("tag 12 bytes", c4.substring(0, c4.length - 8), hex(ci.doFinal(unhex(p4))))
    }
    // PBKDF2: RFC 6070 (SHA-1) and the common SHA-256/SHA-512 cases; expected values from an independent library
    fun pbkdf2(alg: String, pw: String, salt: String, iter: Int, bytes: Int): String =
        hex(javax.crypto.SecretKeyFactory.getInstance(alg).generateSecret(javax.crypto.spec.PBEKeySpec(pw.toCharArray(), salt.toByteArray(), iter, bytes * 8)).encoded)
    c.check("PBKDF2WithHmacSHA1 password c=1 len=20") { expect("pbkdf2", "0c60c80f961f0e71f3a9b524af6012062fe037a6", pbkdf2("PBKDF2WithHmacSHA1", "password", "salt", 1, 20)) }
    c.check("PBKDF2WithHmacSHA1 password c=2 len=20") { expect("pbkdf2", "ea6c014dc72d6f8ccd1ed92ace1d41f0d8de8957", pbkdf2("PBKDF2WithHmacSHA1", "password", "salt", 2, 20)) }
    c.check("PBKDF2WithHmacSHA1 password c=4096 len=20") { expect("pbkdf2", "4b007901b765489abead49d926f721d065a429c1", pbkdf2("PBKDF2WithHmacSHA1", "password", "salt", 4096, 20)) }
    c.check("PBKDF2WithHmacSHA1 password c=4096 len=25") { expect("pbkdf2", "3d2eec4fe41c849b80c8d83662c0e44a8b291a964cf2f07038", pbkdf2("PBKDF2WithHmacSHA1", "passwordPASSWORDpassword", "saltSALTsaltSALTsaltSALTsaltSALTsalt", 4096, 25)) }
    c.check("PBKDF2WithHmacSHA256 password c=1 len=32") { expect("pbkdf2", "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b", pbkdf2("PBKDF2WithHmacSHA256", "password", "salt", 1, 32)) }
    c.check("PBKDF2WithHmacSHA256 password c=4096 len=32") { expect("pbkdf2", "c5e478d59288c841aa530db6845c4c8d962893a001ce4e11a4963873aa98134a", pbkdf2("PBKDF2WithHmacSHA256", "password", "salt", 4096, 32)) }
    c.check("PBKDF2WithHmacSHA512 password c=1 len=64") { expect("pbkdf2", "867f70cf1ade02cff3752599a3a53dc4af34c7a669815ae5d513554e1c8cf252c02d470a285a0501bad999bfe943c08f050235d7d68b1da55e63f73b60a57fce", pbkdf2("PBKDF2WithHmacSHA512", "password", "salt", 1, 64)) }
    c.check("PBKDF2WithHmacSHA512 password c=2 len=100") { expect("pbkdf2", "e1d9c16aa681708a45f5c7c4e215ceb66e011a2e9f0040713f18aefdb866d53cf76cab2868a39b9f7840edce4fef5a82be67335c77a6068e04112754f27ccf4e473e311ad827b68945f4e2dddb204c78e40e2495141e411cd272d020640d673cd34aa29f", pbkdf2("PBKDF2WithHmacSHA512", "password", "salt", 2, 100)) }
    c.check("PBKDF2 unknown name") { try { javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacNOPE"); throw AssertionError("no exception") } catch (e: java.security.NoSuchAlgorithmException) {} }
    c.check("SecureRandom gives different bytes") {
        val r = java.security.SecureRandom()
        val a = ByteArray(32); val b = ByteArray(32)
        r.nextBytes(a); r.nextBytes(b)
        if (hex(a) == hex(b)) throw AssertionError("same bytes twice")
        if (a.all { it == a[0] }) throw AssertionError("constant bytes")
        r.setSeed(1L)
        r.nextInt(); r.nextLong()
    }
}
