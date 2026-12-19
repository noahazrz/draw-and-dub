package com.noahazrz.drawanddub.util;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

public final class WavUtil {
	private WavUtil() {}

	public static void writeWav(Path path, short[] samples, int sampleRate) throws IOException {
		Files.createDirectories(path.getParent());
		int dataLen = samples.length * 2;
		ByteBuffer buf = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN);
		buf.put(new byte[]{'R','I','F','F'});
		buf.putInt(36 + dataLen);
		buf.put(new byte[]{'W','A','V','E'});
		buf.put(new byte[]{'f','m','t',' '});
		buf.putInt(16); // pcm chunk
		buf.putShort((short) 1); // PCM
		buf.putShort((short) 1); // mono
		buf.putInt(sampleRate);
		buf.putInt(sampleRate * 2); // byte rate
		buf.putShort((short) 2); // block align
		buf.putShort((short) 16); // bits
		buf.put(new byte[]{'d','a','t','a'});
		buf.putInt(dataLen);
		for (short s : samples) buf.putShort(s);
		Files.write(path, buf.array());
	}

	public static short[] readWavMono(Path path) throws IOException {
		byte[] bytes = Files.readAllBytes(path);
		if (bytes.length < 44) return new short[0];
		ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
		// very small parser: find "data" chunk
		int pos = 12; // after RIFF header
		int dataOffset = -1;
		int dataSize = 0;
		short channels = 1;
		short bits = 16;
		while (pos + 8 <= bytes.length) {
			String id = new String(bytes, pos, 4);
			int size = buf.getInt(pos + 4);
			if ("fmt ".equals(id) && pos + 24 <= bytes.length) {
				channels = buf.getShort(pos + 10);
				bits = buf.getShort(pos + 22);
			}
			if ("data".equals(id)) {
				dataOffset = pos + 8;
				dataSize = Math.min(size, bytes.length - dataOffset);
				break;
			}
			pos += 8 + size + (size % 2);
		}
		if (dataOffset < 0 || dataSize <= 0) return new short[0];
		int bytesPerSample = Math.max(1, bits / 8);
		int frameCount = dataSize / (bytesPerSample * Math.max(1, channels));
		short[] out = new short[Math.max(0, frameCount)];
		for (int i = 0; i < frameCount; i++) {
			int frameStart = dataOffset + i * bytesPerSample * channels;
			int sample = 0;
			// read first channel only
			if (bits == 16 && frameStart + 1 < bytes.length) {
				sample = buf.getShort(frameStart);
			} else if (bits == 8 && frameStart < bytes.length) {
				sample = ((bytes[frameStart] & 0xFF) - 128) << 8;
			} else {
				sample = 0;
			}
			out[i] = (short) sample;
		}
		return out;
	}

	public static byte[] toWavBytes(short[] samples, int sampleRate) {
		int dataLen = samples.length * 2;
		ByteBuffer buf = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN);
		buf.put(new byte[]{'R','I','F','F'});
		buf.putInt(36 + dataLen);
		buf.put(new byte[]{'W','A','V','E'});
		buf.put(new byte[]{'f','m','t',' '});
		buf.putInt(16);
		buf.putShort((short) 1);
		buf.putShort((short) 1);
		buf.putInt(sampleRate);
		buf.putInt(sampleRate * 2);
		buf.putShort((short) 2);
		buf.putShort((short) 16);
		buf.put(new byte[]{'d','a','t','a'});
		buf.putInt(dataLen);
		for (short s : samples) buf.putShort(s);
		return buf.array();
	}

	public static ByteArrayInputStream toStream(short[] samples, int sampleRate) {
		return new ByteArrayInputStream(toWavBytes(samples, sampleRate));
	}
}
