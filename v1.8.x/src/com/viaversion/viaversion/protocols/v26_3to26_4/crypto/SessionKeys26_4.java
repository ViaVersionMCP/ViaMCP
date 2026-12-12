package com.viaversion.viaversion.protocols.v26_3to26_4.crypto;

import cn.ghostkokoro.viafix.ViaX25519;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Random;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class SessionKeys26_4 {

    public static final String DEFAULT_SERVER_NAME = "server";

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final byte[] HKDF_SALT = ByteBuffer.allocate(24)
            .putLong(3195254534265565831L)
            .putLong(8302438179253405948L)
            .putLong(6794457759077931664L)
            .array();

    private static final byte SEPARATOR = 43;
    private static final char[] BASE_32_HEX = "0123456789ABCDEFGHIJKLMNOPQRSTUV".toCharArray();

    private final SecretKey serverToClientKey;
    private final SecretKey clientToServerKey;
    private final byte[] integrityDigest;
    private final String authenticationDigest;
    private final IvParameterSpec serverToClientIv;
    private final IvParameterSpec clientToServerIv;

    private SessionKeys26_4(SecretKey serverToClientKey, SecretKey clientToServerKey,
                            byte[] integrityDigest, String authenticationDigest) {
        this.serverToClientKey = serverToClientKey;
        this.clientToServerKey = clientToServerKey;
        this.integrityDigest = integrityDigest;
        this.authenticationDigest = authenticationDigest;

        Random ivRandom = new Random(Arrays.hashCode(integrityDigest));
        byte[] serverToClientIv = new byte[16];
        byte[] clientToServerIv = new byte[16];
        ivRandom.nextBytes(serverToClientIv);
        ivRandom.nextBytes(clientToServerIv);
        this.serverToClientIv = new IvParameterSpec(serverToClientIv);
        this.clientToServerIv = new IvParameterSpec(clientToServerIv);
    }

    public static KeyPair createKeyPair() {
        return ViaX25519.createKeyPair();
    }

    public static long createSalt() {
        return RANDOM.nextLong();
    }

    public static PublicKey decodePublicKey(byte[] encoded) throws GeneralSecurityException {
        return ViaX25519.decodePublicKey(encoded);
    }

    public static SessionKeys26_4 create(boolean ownServerSide, KeyPair ownKeyPair, String ownName,
                                         PublicKey peerKey, String peerName, int protocolVersion,
                                         long salt, boolean authenticate) throws GeneralSecurityException {
        PublicKey serverKey = ownServerSide ? ownKeyPair.getPublic() : peerKey;
        PublicKey clientKey = ownServerSide ? peerKey : ownKeyPair.getPublic();
        String serverName = ownServerSide ? ownName : peerName;
        String clientName = ownServerSide ? peerName : ownName;

        String authParams = "a=" + serverName + ";b=" + clientName;
        String connectionParams = authParams + ";protocol=" + protocolVersion;

        byte[] sharedSecret = sharedSecret(ownKeyPair.getPrivate(), peerKey);

        byte[] pseudoRandomKey = hmac(concat(longBytes(salt), HKDF_SALT), sharedSecret);
        SecretKeySpec serverToClientKey = new SecretKeySpec(
                expand(pseudoRandomKey, "a_to_b;" + connectionParams, 16), "AES");
        SecretKeySpec clientToServerKey = new SecretKeySpec(
                expand(pseudoRandomKey, "b_to_a;" + connectionParams, 16), "AES");
        byte[] authenticationKey = expand(pseudoRandomKey, "authenticate;" + authParams, 32);
        byte[] integrityKey = expand(pseudoRandomKey, "verify;" + authParams, 32);

        ByteArrayOutputStream integrityData = new ByteArrayOutputStream();
        integrityData.write(intBytes(protocolVersion), 0, 4);
        integrityData.write(SEPARATOR);
        integrityData.write(longBytes(salt), 0, 8);
        integrityData.write(SEPARATOR);
        integrityData.write(authenticate ? 1 : 2);
        integrityData.write(SEPARATOR);
        writePeer(integrityData, serverName, serverKey);
        integrityData.write(SEPARATOR);
        writePeer(integrityData, clientName, clientKey);

        byte[] integrityDigest = hmac(integrityKey, integrityData.toByteArray());
        byte[] authenticationDigest = hmac(authenticationKey,
                concat(serverKey.getEncoded(), new byte[] { SEPARATOR }, clientKey.getEncoded()));

        return new SessionKeys26_4(serverToClientKey, clientToServerKey, integrityDigest,
                base32Hex(Arrays.copyOf(authenticationDigest, 25)));
    }

    private static byte[] sharedSecret(PrivateKey ownPrivate, PublicKey peerPublic) throws GeneralSecurityException {
        return ViaX25519.sharedSecret(ownPrivate, peerPublic);
    }

    public byte[] integrityDigest() {
        return integrityDigest.clone();
    }

    public String authenticationDigest() {
        return authenticationDigest;
    }

    public Cipher clientboundCipher(int opMode) throws GeneralSecurityException {
        return cipher(opMode, serverToClientKey, serverToClientIv);
    }

    public Cipher serverboundCipher(int opMode) throws GeneralSecurityException {
        return cipher(opMode, clientToServerKey, clientToServerIv);
    }

    private static Cipher cipher(int opMode, SecretKey key, IvParameterSpec iv) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/CFB8/NoPadding");
        cipher.init(opMode, (Key) key, iv);
        return cipher;
    }

    private static void writePeer(ByteArrayOutputStream output, String name, PublicKey key) {
        byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
        output.write(nameBytes, 0, nameBytes.length);
        output.write(SEPARATOR);
        byte[] encoded = key.getEncoded();
        output.write(encoded, 0, encoded.length);
    }

    private static byte[] expand(byte[] pseudoRandomKey, String info, int length) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(pseudoRandomKey,
                concat(info.getBytes(StandardCharsets.UTF_8), new byte[] { 1 })), length);
    }

    private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    private static byte[] concat(byte[]... arrays) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        for (byte[] array : arrays) {
            output.write(array, 0, array.length);
        }
        return output.toByteArray();
    }

    private static byte[] longBytes(long value) {
        return ByteBuffer.allocate(8).putLong(value).array();
    }

    private static byte[] intBytes(int value) {
        return ByteBuffer.allocate(4).putInt(value).array();
    }

    private static String base32Hex(byte[] data) {
        StringBuilder builder = new StringBuilder(data.length * 8 / 5);
        for (int i = 0; i < data.length; i += 5) {
            long buffer = 0L;
            for (int j = 0; j < 5; ++j) {
                buffer = buffer << 8 | (long) (data[i + j] & 255);
            }
            for (int shift = 35; shift >= 0; shift -= 5) {
                builder.append(BASE_32_HEX[(int) (buffer >> shift) & 31]);
            }
        }
        return builder.toString();
    }
}
