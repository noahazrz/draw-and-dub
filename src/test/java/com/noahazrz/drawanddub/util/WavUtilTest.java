package com.noahazrz.drawanddub.util;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class WavUtilTest {
	@Test
	void roundTripWav() throws Exception {
		short[] samples = new short[200];
		for (int i = 0; i < samples.length; i++) samples[i] = (short) (i * 10);
		Path tmp = Files.createTempFile("drawanddub-test", ".wav");
		try {
			WavUtil.writeWav(tmp, samples, 22050);
			short[] read = WavUtil.readWavMono(tmp);
			assertEquals(samples.length, read.length);
			assertArrayEquals(samples, read);
		} finally {
			Files.deleteIfExists(tmp);
		}
	}
}
