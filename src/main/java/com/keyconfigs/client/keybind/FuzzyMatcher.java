package com.keyconfigs.client.keybind;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Fuzzy text matching used by the keybind search bar.
 *
 * Scoring is "lower is better". A field is scored against every query token and the
 * best tier wins:
 * <ol>
 *     <li>exact match</li>
 *     <li>prefix of the whole field</li>
 *     <li>prefix of any word in the field</li>
 *     <li>substring</li>
 *     <li>subsequence (characters appear in order, gaps allowed)</li>
 *     <li>Levenshtein distance within a length-dependent tolerance (typos)</li>
 * </ol>
 * All tokens must match somewhere for a result to be included.
 */
public final class FuzzyMatcher {
	public static final int NO_MATCH = Integer.MAX_VALUE;

	private static final int EXACT = 0;
	private static final int PREFIX = 10;
	private static final int WORD_PREFIX = 25;
	private static final int SUBSTRING = 50;
	private static final int SUBSEQUENCE = 120;
	private static final int TYPO = 300;

	private FuzzyMatcher() {
	}

	/** A compiled query. Reuse one instance per keystroke so distances are cached. */
	public static final class Query {
		private final String text;
		private final String[] tokens;
		private final Map<String, Integer> distanceCache = new HashMap<>();

		public Query(String raw) {
			this.text = raw == null ? "" : raw.toLowerCase(Locale.ROOT).trim();
			this.tokens = this.text.isEmpty() ? new String[0] : this.text.split("\\s+");
		}

		public boolean isEmpty() {
			return tokens.length == 0;
		}

		public String text() {
			return text;
		}

		/** Best (lowest) score across the supplied fields, or {@link #NO_MATCH}. */
		public int scoreFields(String... fields) {
			if (isEmpty()) {
				return 0;
			}
			int total = 0;
			for (String token : tokens) {
				int best = NO_MATCH;
				for (String field : fields) {
					if (field == null || field.isEmpty()) {
						continue;
					}
					best = Math.min(best, scoreToken(token, field.toLowerCase(Locale.ROOT)));
				}
				if (best == NO_MATCH) {
					return NO_MATCH;
				}
				total += best;
			}
			return total;
		}

		private int scoreToken(String token, String field) {
			if (field.equals(token)) {
				return EXACT;
			}
			if (field.startsWith(token)) {
				return PREFIX + Math.min(field.length() - token.length(), 9);
			}

			int wordStart = indexOfWordPrefix(field, token);
			if (wordStart >= 0) {
				return WORD_PREFIX + Math.min(wordStart, 9);
			}

			int substringAt = field.indexOf(token);
			if (substringAt >= 0) {
				return SUBSTRING + Math.min(substringAt, 20);
			}

			if (isSubsequence(token, field)) {
				return SUBSEQUENCE + Math.min(field.length() - token.length(), 30);
			}

			int tolerance = toleranceFor(token.length());
			if (tolerance > 0) {
				int best = distance(token, field);
				for (String word : field.split("[^a-z0-9]+")) {
					if (!word.isEmpty() && Math.abs(word.length() - token.length()) <= tolerance) {
						best = Math.min(best, distance(token, word));
					}
				}
				if (best <= tolerance) {
					return TYPO + best * 10;
				}
			}
			return NO_MATCH;
		}

		private int distance(String a, String b) {
			String cacheKey = a + '\u0000' + b;
			Integer cached = distanceCache.get(cacheKey);
			if (cached != null) {
				return cached;
			}
			int value = levenshtein(a, b);
			if (distanceCache.size() < 4096) {
				distanceCache.put(cacheKey, value);
			}
			return value;
		}
	}

	/** How many typos we tolerate for a token of this length. */
	public static int toleranceFor(int tokenLength) {
		if (tokenLength <= 2) {
			return 0;
		}
		if (tokenLength <= 4) {
			return 1;
		}
		if (tokenLength <= 7) {
			return 2;
		}
		return 3;
	}

	private static int indexOfWordPrefix(String field, String token) {
		int i = 0;
		while (i < field.length()) {
			while (i < field.length() && !Character.isLetterOrDigit(field.charAt(i))) {
				i++;
			}
			int wordStart = i;
			while (i < field.length() && Character.isLetterOrDigit(field.charAt(i))) {
				i++;
			}
			if (i - wordStart > 0 && field.startsWith(token, wordStart)) {
				return wordStart;
			}
		}
		return -1;
	}

	private static boolean isSubsequence(String needle, String haystack) {
		int j = 0;
		for (int i = 0; i < haystack.length() && j < needle.length(); i++) {
			if (haystack.charAt(i) == needle.charAt(j)) {
				j++;
			}
		}
		return j == needle.length();
	}

	/** Iterative Levenshtein edit distance (insert/delete/substitute, cost 1 each). */
	public static int levenshtein(String a, String b) {
		int aLen = a.length();
		int bLen = b.length();
		if (aLen == 0) {
			return bLen;
		}
		if (bLen == 0) {
			return aLen;
		}

		int[] previous = new int[bLen + 1];
		int[] current = new int[bLen + 1];
		for (int j = 0; j <= bLen; j++) {
			previous[j] = j;
		}

		for (int i = 1; i <= aLen; i++) {
			current[0] = i;
			char aChar = a.charAt(i - 1);
			for (int j = 1; j <= bLen; j++) {
				int cost = aChar == b.charAt(j - 1) ? 0 : 1;
				current[j] = Math.min(
						Math.min(current[j - 1] + 1, previous[j] + 1),
						previous[j - 1] + cost
				);
			}
			int[] swap = previous;
			previous = current;
			current = swap;
		}
		return previous[bLen];
	}

	/**
	 * Splits a translated label into searchable tokens so queries can match a single
	 * word, e.g. "sprint" inside "Toggle Sprint".
	 */
	public static List<String> words(String label) {
		List<String> out = new ArrayList<>();
		if (label == null) {
			return out;
		}
		for (String word : label.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
			if (!word.isEmpty()) {
				out.add(word);
			}
		}
		return out;
	}
}
