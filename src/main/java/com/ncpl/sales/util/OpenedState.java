package com.ncpl.sales.util;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * What an order looked like when its edit screen was opened, so an update cannot silently
 * overwrite, or repeat, somebody else's changes. Rows are keyed by item id; "" is the header.
 */
// shortcut: compared just before saving, not locked, so two updates in the same instant can both pass
public final class OpenedState {

	public static final String MESSAGE = "Someone else changed this order after you opened it. "
			+ "Reload the page and check before updating.";

	private OpenedState() {
	}

	public static String row(Object... values) {
		return Integer.toHexString(Arrays.hashCode(Arrays.stream(values).map(String::valueOf).toArray()));
	}

	public static String encode(Map<String, String> rows) {
		StringBuilder out = new StringBuilder();
		rows.forEach((id, hash) -> out.append(id).append('=').append(hash).append(';'));
		return out.toString();
	}

	/**
	 * True when a row was added or altered since {@code opened}, or a submitted item no longer exists.
	 * A row that is gone and not submitted is fine: the user deletes items from this same screen.
	 */
	public static boolean changed(String opened, Map<String, String> current, Collection<String> submittedIds) {
		if (opened == null || opened.isEmpty()) {
			return false;
		}
		Map<String, String> before = new LinkedHashMap<>();
		for (String pair : opened.split(";")) {
			int at = pair.lastIndexOf('=');
			if (at >= 0) {
				before.put(pair.substring(0, at), pair.substring(at + 1));
			}
		}
		for (Map.Entry<String, String> now : current.entrySet()) {
			if (!Objects.equals(before.get(now.getKey()), now.getValue())) {
				return true;
			}
		}
		return submittedIds.stream()
				.anyMatch(id -> id != null && !id.isEmpty() && before.containsKey(id) && !current.containsKey(id));
	}
}
