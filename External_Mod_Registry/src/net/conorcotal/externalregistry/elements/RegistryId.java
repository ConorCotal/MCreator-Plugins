package net.conorcotal.externalregistry.elements;

import java.util.regex.Pattern;

final class RegistryId {
	private static final Pattern VALID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9/._-]+");

	private RegistryId() {
	}

	static boolean isValid(String value) {
		return value != null && VALID.matcher(value).matches();
	}
}
