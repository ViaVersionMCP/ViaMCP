package cn.ghostkokoro.viafix;

import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.util.Arrays;

public final class ViaX25519 {

    private static final BigInteger P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19));
    private static final BigInteger A24 = BigInteger.valueOf(121665);
    private static final byte[] BASE_POINT = new byte[32];
    private static final byte[] SPKI_PREFIX = {
            0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x6e, 0x03, 0x21, 0x00
    };

    private static final SecureRandom RANDOM = new SecureRandom();

    static {
        BASE_POINT[0] = 9;
    }

    private ViaX25519() {
    }

    public static KeyPair createKeyPair() {
        byte[] privateKey = new byte[32];
        RANDOM.nextBytes(privateKey);
        byte[] publicKey = scalarMult(privateKey, BASE_POINT);
        return new KeyPair(new PublicKeyImpl(publicKey, encodePublicKey(publicKey)),
                new PrivateKeyImpl(privateKey));
    }

    public static byte[] sharedSecret(PrivateKey ownPrivate, PublicKey peerPublic) throws GeneralSecurityException {
        if (!(ownPrivate instanceof PrivateKeyImpl)) {
            throw new GeneralSecurityException("Unsupported private key: " + ownPrivate.getClass().getName());
        }
        if (!(peerPublic instanceof PublicKeyImpl)) {
            throw new GeneralSecurityException("Unsupported public key: " + peerPublic.getClass().getName());
        }
        return scalarMult(((PrivateKeyImpl) ownPrivate).raw, ((PublicKeyImpl) peerPublic).raw);
    }

    public static PublicKey decodePublicKey(byte[] encoded) throws GeneralSecurityException {
        byte[] raw = extractRaw(encoded);
        if (raw == null) {
            throw new GeneralSecurityException("Wrong curve parameters");
        }
        return new PublicKeyImpl(raw, encoded.clone());
    }

    public static byte[] encodePublicKey(byte[] raw) {
        byte[] out = new byte[SPKI_PREFIX.length + 32];
        System.arraycopy(SPKI_PREFIX, 0, out, 0, SPKI_PREFIX.length);
        System.arraycopy(raw, 0, out, SPKI_PREFIX.length, 32);
        return out;
    }

    public static byte[] extractRaw(byte[] encoded) {
        if (encoded == null) {
            return null;
        }
        if (encoded.length == 32) {
            return encoded.clone();
        }
        if (encoded.length == SPKI_PREFIX.length + 32) {
            boolean matches = true;
            for (int i = 0; i < SPKI_PREFIX.length; i++) {
                if (encoded[i] != SPKI_PREFIX[i]) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                return Arrays.copyOfRange(encoded, SPKI_PREFIX.length, encoded.length);
            }
        }
        if (encoded.length >= 35) {
            int off = encoded.length - 35;
            if ((encoded[off] & 0xff) == 0x03 && (encoded[off + 1] & 0xff) == 0x21
                    && (encoded[off + 2] & 0xff) == 0x00) {
                return Arrays.copyOfRange(encoded, off + 3, encoded.length);
            }
        }
        return null;
    }

    public static byte[] scalarMult(byte[] kIn, byte[] uIn) {
        byte[] k = kIn.clone();
        k[0] &= (byte) 248;
        k[31] &= (byte) 127;
        k[31] |= (byte) 64;

        byte[] u = uIn.clone();
        u[31] &= (byte) 127;

        BigInteger x1 = fromLittleEndian(u);
        BigInteger x2 = BigInteger.ONE;
        BigInteger z2 = BigInteger.ZERO;
        BigInteger x3 = x1;
        BigInteger z3 = BigInteger.ONE;
        int swap = 0;

        for (int t = 254; t >= 0; t--) {
            int kt = (k[t >> 3] >> (t & 7)) & 1;
            swap ^= kt;
            if (swap != 0) {
                BigInteger tmp = x2;
                x2 = x3;
                x3 = tmp;
                tmp = z2;
                z2 = z3;
                z3 = tmp;
            }
            swap = kt;

            BigInteger a = x2.add(z2).mod(P);
            BigInteger aa = a.multiply(a).mod(P);
            BigInteger b = x2.subtract(z2).mod(P);
            BigInteger bb = b.multiply(b).mod(P);
            BigInteger e = aa.subtract(bb).mod(P);
            BigInteger c = x3.add(z3).mod(P);
            BigInteger d = x3.subtract(z3).mod(P);
            BigInteger da = d.multiply(a).mod(P);
            BigInteger cb = c.multiply(b).mod(P);
            BigInteger daPlusCb = da.add(cb).mod(P);
            BigInteger daMinusCb = da.subtract(cb).mod(P);

            x3 = daPlusCb.multiply(daPlusCb).mod(P);
            z3 = x1.multiply(daMinusCb.multiply(daMinusCb).mod(P)).mod(P);
            x2 = aa.multiply(bb).mod(P);
            z2 = e.multiply(aa.add(A24.multiply(e)).mod(P)).mod(P);
        }

        if (swap != 0) {
            BigInteger tmp = x2;
            x2 = x3;
            x3 = tmp;
            tmp = z2;
            z2 = z3;
            z3 = tmp;
        }

        BigInteger result;
        try {
            result = x2.multiply(z2.modInverse(P)).mod(P);
        } catch (ArithmeticException e) {
            return new byte[32];
        }
        return toLittleEndian(result);
    }

    private static BigInteger fromLittleEndian(byte[] value) {
        byte[] bigEndian = new byte[value.length + 1];
        for (int i = 0; i < value.length; i++) {
            bigEndian[value.length - i] = value[i];
        }
        return new BigInteger(bigEndian);
    }

    private static byte[] toLittleEndian(BigInteger value) {
        byte[] bigEndian = value.toByteArray();
        byte[] out = new byte[32];
        for (int i = 0; i < 32 && i < bigEndian.length; i++) {
            out[i] = bigEndian[bigEndian.length - 1 - i];
        }
        return out;
    }

    public static final class PrivateKeyImpl implements PrivateKey {
        private static final long serialVersionUID = 1L;
        private final byte[] raw;

        public PrivateKeyImpl(byte[] raw) {
            this.raw = raw.clone();
        }

        public byte[] raw() {
            return raw.clone();
        }

        @Override
        public String getAlgorithm() {
            return "XDH";
        }

        @Override
        public String getFormat() {
            return "PKCS#8";
        }

        @Override
        public byte[] getEncoded() {
            byte[] out = new byte[16 + 32];
            byte[] prefix = {
                    0x30, 0x2e, 0x02, 0x01, 0x00, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x6e,
                    0x04, 0x22, 0x04, 0x20
            };
            System.arraycopy(prefix, 0, out, 0, prefix.length);
            System.arraycopy(raw, 0, out, prefix.length, 32);
            return out;
        }
    }

    public static final class PublicKeyImpl implements PublicKey {
        private static final long serialVersionUID = 1L;
        private final byte[] raw;
        private final byte[] encoded;

        public PublicKeyImpl(byte[] raw, byte[] encoded) {
            this.raw = raw.clone();
            this.encoded = encoded.clone();
        }

        public byte[] raw() {
            return raw.clone();
        }

        @Override
        public String getAlgorithm() {
            return "XDH";
        }

        @Override
        public String getFormat() {
            return "X.509";
        }

        @Override
        public byte[] getEncoded() {
            return encoded.clone();
        }
    }
}
