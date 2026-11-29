package edu.esprit.studymate.data;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Offline lesson assistant. It never invents anything: it splits the lesson into passages,
 * ranks them against the question (BM25) and returns the best passage(s) of the lesson itself.
 * If nothing in the lesson matches the question well enough, it says so.
 * No network, no model download: pure Java, runs instantly on the phone.
 */
public final class OfflineAssistant {
    private OfflineAssistant() {}

    public static final class Answer {
        public final boolean found;
        public final String text;

        Answer(boolean found, String text) {
            this.found = found;
            this.text = text;
        }
    }

    private static final int MAX_CHUNK_CHARS = 650;
    private static final double MIN_COVERAGE = 0.5;   // share of the question's meaning found in the passage
    private static final double K1 = 1.2;
    private static final double B = 0.75;

    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            // French
            "le", "la", "les", "l", "un", "une", "des", "du", "de", "d", "et", "ou", "a", "au", "aux",
            "en", "dans", "sur", "sous", "par", "pour", "avec", "sans", "ce", "ces", "cet", "cette",
            "qui", "que", "quoi", "quel", "quelle", "quels", "quelles", "dont", "ou", "est", "sont",
            "etre", "ete", "suis", "es", "sommes", "etes", "ai", "as", "avons", "avez", "ont", "avoir",
            "fait", "faire", "il", "elle", "ils", "elles", "on", "nous", "vous", "je", "tu", "me", "te",
            "se", "sa", "son", "ses", "mon", "ma", "mes", "ton", "ta", "tes", "leur", "leurs", "ne",
            "pas", "plus", "moins", "tres", "aussi", "donc", "mais", "car", "ni", "si", "comme", "entre",
            "vers", "chez", "qu", "n", "s", "c", "j", "m", "t", "y", "peut", "peuvent", "cela", "ceci",
            "comment", "pourquoi", "quand", "combien", "expliquer", "explique", "expliquez", "definir",
            "definis", "definissez", "donne", "donner", "donnez", "dis", "dire", "parle", "parler",
            "veut", "veux", "voudrais", "svp", "stp", "bonjour", "salut", "merci",
            "sert", "servent", "servir", "fonctionne", "fonctionnent", "fonctionner", "marche", "marchent", "signifie", "signifier", "veut", "exemple", "exemples", "different", "differents", "difference", "differences",
            // English
            "the", "an", "of", "and", "or", "to", "in", "on", "at", "by", "for", "with", "from", "is",
            "are", "was", "were", "be", "been", "it", "its", "this", "that", "these", "those", "what",
            "which", "who", "whom", "how", "why", "when", "where", "do", "does", "did", "can", "could",
            "should", "would", "will", "me", "my", "your", "explain", "tell", "about", "please", "between"
    ));

    /** Answers a question using only the given lesson text. */
    public static Answer answer(String question, String lessonContent) {
        List<String> queryTerms = new ArrayList<>(new LinkedHashSet<>(tokens(question)));
        if (queryTerms.isEmpty()) {
            return new Answer(false,
                    "Posez votre question avec quelques mots-clés, par exemple : « Qu’est-ce qu’un data mart ? ».");
        }
        if (lessonContent == null || lessonContent.trim().isEmpty()) {
            return new Answer(false, "Cette leçon ne contient pas encore de texte.");
        }

        List<String> chunks = chunk(lessonContent);
        int n = chunks.size();
        List<Map<String, Integer>> frequencies = new ArrayList<>();
        List<Integer> lengths = new ArrayList<>();
        Set<String> vocabulary = new HashSet<>();
        double totalLength = 0;
        for (String chunk : chunks) {
            List<String> tokens = tokens(chunk);
            Map<String, Integer> counts = new HashMap<>();
            for (String token : tokens) counts.merge(token, 1, Integer::sum);
            vocabulary.addAll(counts.keySet());
            frequencies.add(counts);
            lengths.add(tokens.size());
            totalLength += tokens.size();
        }
        double averageLength = Math.max(1, totalLength / n);

        // For each question word, the lesson words that count as the same word (plural, noun/verb form).
        int q = queryTerms.size();
        int[][] tf = new int[n][q];
        int[] documentFrequency = new int[q];
        for (int j = 0; j < q; j++) {
            Set<String> variants = new HashSet<>();
            for (String word : vocabulary) {
                if (related(queryTerms.get(j), word)) variants.add(word);
            }
            for (int i = 0; i < n; i++) {
                int count = 0;
                for (String word : variants) {
                    Integer c = frequencies.get(i).get(word);
                    if (c != null) count += c;
                }
                tf[i][j] = count;
                if (count > 0) documentFrequency[j]++;
            }
        }

        double[] idf = new double[q];
        double maxIdfSum = 0;
        for (int j = 0; j < q; j++) {
            idf[j] = Math.log(1 + (n - documentFrequency[j] + 0.5) / (documentFrequency[j] + 0.5));
            maxIdfSum += idf[j];
        }
        double[] scores = new double[n];
        double[] coverage = new double[n];
        for (int i = 0; i < n; i++) {
            double matchedWeight = 0;
            for (int j = 0; j < q; j++) {
                if (tf[i][j] == 0) continue;
                matchedWeight += idf[j];
                scores[i] += idf[j] * (tf[i][j] * (K1 + 1))
                        / (tf[i][j] + K1 * (1 - B + B * lengths.get(i) / averageLength));
            }
            coverage[i] = maxIdfSum == 0 ? 0 : matchedWeight / maxIdfSum;
        }

        int best = -1;
        for (int i = 0; i < n; i++) {
            if (scores[i] > 0 && (best == -1 || scores[i] > scores[best])) best = i;
        }
        if (best == -1 || coverage[best] < MIN_COVERAGE) {
            return new Answer(false,
                    "Ce point n’est pas traité dans cette leçon. Reformulez avec d’autres mots, "
                            + "ou relisez le texte de la leçon.");
        }

        // Add the runner-up when it is almost as relevant and also covers the question.
        int second = -1;
        for (int i = 0; i < n; i++) {
            if (i == best || scores[i] <= 0 || coverage[i] < MIN_COVERAGE) continue;
            if (scores[i] >= 0.8 * scores[best] && (second == -1 || scores[i] > scores[second])) second = i;
        }
        StringBuilder text = new StringBuilder("D’après la leçon :\n\n").append(chunks.get(best));
        if (second != -1) text.append("\n\n").append(chunks.get(second));
        return new Answer(true, text.toString());
    }

    // ----- splitting the lesson into passages -----

    /** Blocks are separated by blank lines; long blocks are cut by lines and keep their heading. */
    static List<String> chunk(String content) {
        List<String> chunks = new ArrayList<>();
        for (String block : content.replace("\r", "").split("\n\\s*\n")) {
            String[] lines = block.trim().split("\n");
            if (lines.length == 0 || lines[0].trim().isEmpty()) continue;
            String joined = block.trim();
            if (joined.length() <= MAX_CHUNK_CHARS) {
                chunks.add(joined);
                continue;
            }
            String heading = "";
            int start = 0;
            if (lines.length > 1 && looksLikeHeading(lines[0])) {
                heading = lines[0].trim();
                start = 1;
            }
            StringBuilder current = new StringBuilder();
            for (int i = start; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.isEmpty()) continue;
                if (current.length() > 0 && current.length() + line.length() > MAX_CHUNK_CHARS) {
                    chunks.add(withHeading(heading, current.toString()));
                    current.setLength(0);
                }
                if (current.length() > 0) current.append('\n');
                current.append(line);
            }
            if (current.length() > 0) chunks.add(withHeading(heading, current.toString()));
        }
        if (chunks.isEmpty()) chunks.add(content.trim());
        return chunks;
    }

    private static boolean looksLikeHeading(String line) {
        String t = line.trim();
        return t.length() <= 90 && !t.startsWith("-") && !t.endsWith(".");
    }

    private static String withHeading(String heading, String body) {
        return heading.isEmpty() ? body : heading + "\n" + body;
    }

    // ----- text processing -----

    static List<String> tokens(String text) {
        List<String> result = new ArrayList<>();
        if (text == null) return result;
        String normalized = Normalizer.normalize(text.toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replaceAll("[^a-z0-9]+", " ");
        for (String word : normalized.trim().split("\\s+")) {
            if (word.isEmpty() || STOP_WORDS.contains(word)) continue;
            if (word.length() == 1 && !Character.isDigit(word.charAt(0))) continue;
            result.add(stem(word));
        }
        return result;
    }

    /** Same word? Equal, or long words sharing a long prefix (centraliser / centralisation). */
    static boolean related(String a, String b) {
        if (a.equals(b)) return true;
        if (a.length() < 6 || b.length() < 6) return false;
        int prefix = 0;
        int max = Math.min(a.length(), b.length());
        while (prefix < max && a.charAt(prefix) == b.charAt(prefix)) prefix++;
        return prefix >= 6 && prefix >= max - 3;
    }

    /** Very light stemming: plurals and a few common endings, so « données » matches « donnée ». */
    static String stem(String word) {
        String w = word;
        if (w.length() > 4 && (w.endsWith("s") || w.endsWith("x"))) w = w.substring(0, w.length() - 1);
        if (w.length() > 6 && w.endsWith("ment")) w = w.substring(0, w.length() - 4);
        if (w.length() > 4 && w.endsWith("e")) w = w.substring(0, w.length() - 1);
        return w;
    }
}
