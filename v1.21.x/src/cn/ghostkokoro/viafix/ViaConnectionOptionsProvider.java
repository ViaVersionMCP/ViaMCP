package cn.ghostkokoro.viafix;

import java.security.GeneralSecurityException;

import javax.crypto.Cipher;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.SessionKeys26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.ConnectionOptionsProvider;

import io.netty.channel.ChannelPipeline;
import net.minecraft.network.CompressionDecoder;
import net.minecraft.network.CompressionEncoder;

public final class ViaConnectionOptionsProvider implements ConnectionOptionsProvider {

    @Override
    public void applyInbound(UserConnection connection, byte options, int compressionThreshold) {
        if ((options & ENCRYPTION) != 0) {
            SessionKeys26_4 keys = ViaKeyExchangeProvider.sessionKeys(connection);
            if (keys != null) {
                try {
                    Via26_4Ciphers.installDecrypt(connection.getChannel().pipeline(),
                            keys.clientboundCipher(Cipher.DECRYPT_MODE));
                } catch (GeneralSecurityException e) {
                    throw new RuntimeException("Failed to install inbound 26.4 cipher", e);
                }
            }
        }

        if ((options & COMPRESSION) != 0 && compressionThreshold >= 0) {
            enableInboundCompression(connection.getChannel().pipeline(), compressionThreshold);
        }
    }

    @Override
    public void applyOutbound(UserConnection connection, byte options, int compressionThreshold) {
        if ((options & ENCRYPTION) != 0) {
            SessionKeys26_4 keys = ViaKeyExchangeProvider.sessionKeys(connection);
            if (keys != null) {
                try {
                    Via26_4Ciphers.installEncrypt(connection.getChannel().pipeline(),
                            keys.serverboundCipher(Cipher.ENCRYPT_MODE));
                } catch (GeneralSecurityException e) {
                    throw new RuntimeException("Failed to install outbound 26.4 cipher", e);
                }
            }
        }

        if ((options & COMPRESSION) != 0 && compressionThreshold >= 0) {
            enableOutboundCompression(connection.getChannel().pipeline(), compressionThreshold);
        }
    }

    private static void enableInboundCompression(ChannelPipeline pipeline, int threshold) {
        Object existing = pipeline.get("decompress");
        if (existing instanceof CompressionDecoder) {
            ((CompressionDecoder) existing).setThreshold(threshold, true);
        } else if (existing == null) {
            String anchor = pipeline.get("via-decoder") != null ? "via-decoder" : "decoder";
            pipeline.addBefore(anchor, "decompress", new CompressionDecoder(threshold, true));
        }
    }

    private static void enableOutboundCompression(ChannelPipeline pipeline, int threshold) {
        Object existing = pipeline.get("compress");
        if (existing instanceof CompressionEncoder) {
            ((CompressionEncoder) existing).setThreshold(threshold);
        } else if (existing == null) {
            String anchor = pipeline.get("via-encoder") != null ? "via-encoder" : "encoder";
            pipeline.addBefore(anchor, "compress", new CompressionEncoder(threshold));
        }
    }
}
