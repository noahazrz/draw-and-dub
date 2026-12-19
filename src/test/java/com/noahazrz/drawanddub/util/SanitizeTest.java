package com.noahazrz.drawanddub.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SanitizeTest {
	@Test
	void fileNameSanitizesNamespace() {
		assertEquals("minecraft__stone", Sanitize.fileName("minecraft:stone"));
	}

	@Test
	void fileNameHandlesPath() {
		assertEquals("minecraft__textures__block__stone.png", Sanitize.fileName("minecraft:textures/block/stone.png"));
	}

	@Test
	void fileNameHandlesNull() {
		assertEquals("unknown", Sanitize.fileName(null));
		assertEquals("unknown", Sanitize.fileName("   "));
	}
}
