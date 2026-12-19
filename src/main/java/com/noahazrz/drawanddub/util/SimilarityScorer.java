package com.noahazrz.drawanddub.util;

/**
 * Simple, permissive similarity scorer for audio.
 * Compares normalized RMS envelope of two mono PCM signals.
 * Returns 0..1 where 1 is identical envelope shape.
 *
 * This is intentionally not a strict voice-matching algorithm: it's a playful
 * "did you at least try to match the vibe/timing" check.
 */
public final class SimilarityScorer {
	private SimilarityScorer() {}

	public static float score(short[] a, short[] b) {
		if (a == null || b == null || a.length == 0 || b.length == 0) return 0f;
		float[] ea = envelope(a, 256);
		float[] eb = envelope(b, 256);
		return cosine(ea, eb);
	}

	static float[] envelope(short[] samples, int bins) {
		float[] out = new float[bins];
		int n = samples.length;
		for (int i = 0; i < bins; i++) {
			int start = (int) ((long) i * n / bins);
			int end = (int) ((long) (i + 1) * n / bins);
			if (end <= start) end = Math.min(start + 1, n);
			double sum = 0;
			for (int j = start; j < end; j++) {
				double v = samples[j] / 32768.0;
				sum += v * v;
			}
			out[i] = (float) Math.sqrt(sum / Math.max(1, end - start));
		}
		// normalize
		float max = 0f;
		for (float v : out) if (v > max) max = v;
		if (max > 0) {
			for (int i = 0; i < out.length; i++) out[i] /= max;
		}
		return out;
	}

	static float cosine(float[] a, float[] b) {
		int n = Math.min(a.length, b.length);
		double dot = 0, na = 0, nb = 0;
		for (int i = 0; i < n; i++) {
			dot += (double) a[i] * b[i];
			na += (double) a[i] * a[i];
			nb += (double) b[i] * b[i];
		}
		if (na == 0 || nb == 0) return 0f;
		double v = dot / (Math.sqrt(na) * Math.sqrt(nb));
		if (v < 0) v = 0;
		if (v > 1) v = 1;
		return (float) v;
	}
}
