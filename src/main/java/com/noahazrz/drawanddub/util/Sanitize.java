package com.noahazrz.drawanddub.util;

public final class Sanitize {
	private Sanitize() {}

	/** Turn an id like minecraft:stone into a safe filename segment. */
	public static String fileName(String id) {
		if (id == null || id.isBlank()) return "unknown";
		String s = id.trim().toLowerCase();
		StringBuilder sb = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_' || c == '.') {
				sb.append(c);
			} else if (c == ':' || c == '/' || c == '\\') {
				sb.append("__");
			} else {
				sb.append('_');
			}
		}
		return sb.length() == 0 ? "unknown" : sb.toString();
	}
}
