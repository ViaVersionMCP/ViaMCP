package cn.ghostkokoro.viafix;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.MessageToByteEncoder;
import io.netty.handler.codec.MessageToMessageDecoder;

import javax.crypto.Cipher;
import javax.crypto.ShortBufferException;
import java.util.List;

public final class Via26_4Ciphers {

    private static final String DECRYPT = "via26_4-decrypt";
    private static final String ENCRYPT = "via26_4-encrypt";

    private Via26_4Ciphers() {
    }

    public static void installDecrypt(ChannelPipeline pipeline, Cipher cipher) {
        if (pipeline.get(DECRYPT) == null) {
            pipeline.addBefore("splitter", DECRYPT, new Decoder(cipher));
        }
    }

    public static void installEncrypt(ChannelPipeline pipeline, Cipher cipher) {
        if (pipeline.get(ENCRYPT) == null) {
            pipeline.addBefore("prepender", ENCRYPT, new Encoder(cipher));
        }
    }

    private static final class Decoder extends MessageToMessageDecoder<ByteBuf> {
        private final Cipher cipher;

        Decoder(Cipher cipher) {
            this.cipher = cipher;
        }

        @Override
        protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) throws ShortBufferException {
            int length = in.readableBytes();
            byte[] input = new byte[length];
            in.readBytes(input);
            ByteBuf output = ctx.alloc().heapBuffer(cipher.getOutputSize(length));
            try {
                output.writerIndex(cipher.update(input, 0, length, output.array(), output.arrayOffset()));
                out.add(output);
            } catch (Throwable t) {
                output.release();
                throw t;
            }
        }
    }

    private static final class Encoder extends MessageToByteEncoder<ByteBuf> {
        private final Cipher cipher;

        Encoder(Cipher cipher) {
            this.cipher = cipher;
        }

        @Override
        protected void encode(ChannelHandlerContext ctx, ByteBuf in, ByteBuf out) throws ShortBufferException {
            int length = in.readableBytes();
            byte[] input = new byte[length];
            in.readBytes(input);
            int outputSize = cipher.getOutputSize(length);
            out.ensureWritable(outputSize);
            byte[] output = new byte[outputSize];
            int written = cipher.update(input, 0, length, output, 0);
            out.writeBytes(output, 0, written);
        }
    }
}
