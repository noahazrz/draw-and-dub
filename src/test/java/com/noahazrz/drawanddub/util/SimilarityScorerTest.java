package com.noahazrz.drawanddub.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SimilarityScorerTest {
	@Test
	void identicalSignalsScoreHigh() {
		short[] a = new short[1000];
		for (int i = 0; i < a.length; i++) a[i] = (short) (Math.sin(i * 0.1) * 10000);
		float score = SimilarityScorer.score(a, a);
		assertTrue(score > 0.99f, "Expected high score, got " + score);
	}

	@Test
	void differentSignalsScoreLower() {
		short[] a = new short[1000];
		short[] b = new short[1000];
		for (int i = 0; i < a.length; i++) {
			a[i] = (short) (Math.sin(i * 0.1) * 10000);
			b[i] = (short) (i < 500 ? 10000 : -10000);
		}
		float score = SimilarityScorer.score(a, b);
		assertTrue(score < 0.95f, "Expected lower score, got " + score);
	}

	@Test
	void emptyReturnsZero() {
		assertEquals(0f, SimilarityScorer.score(new short[0], new short[10]));
		assertEquals(0f, SimilarityScorer.score(null, new short[10]));
	}
}
