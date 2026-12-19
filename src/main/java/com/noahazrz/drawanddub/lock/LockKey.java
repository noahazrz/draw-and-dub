package com.noahazrz.drawanddub.lock;

import java.util.Objects;

public record LockKey(LockKind kind, String id) {
	public LockKey {
		Objects.requireNonNull(kind, "kind");
		Objects.requireNonNull(id, "id");
		id = id.trim().toLowerCase();
	}

	public String serialized() {
		return kind.name() + "|" + id;
	}

	public static LockKey parse(String s) {
		int idx = s.indexOf('|');
		if (idx < 0) throw new IllegalArgumentException("Bad lock key: " + s);
		LockKind kind = LockKind.valueOf(s.substring(0, idx));
		String id = s.substring(idx + 1);
		return new LockKey(kind, id);
	}

	@Override
	public String toString() {
		return serialized();
	}
}
