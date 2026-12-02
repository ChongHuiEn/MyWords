package mywords.logic;

import java.util.Locale;
import mywords.model.Phrase;
import mywords.model.Suggestion;

/** Validates AI candidates and offers relevant saved phrases as fallback. */
public class SuggestionService
{
    public static final int MAX_FALLBACK_CHOICES = 3;

    /**
     * Returns matching saved phrases as local choices. This does not require
     * AI-reuse consent because these choices stay in the app.
     */
    public Suggestion[] savedPhraseFallback(String requestId, String keywords,
                                            Phrase[] savedPhrases)
    {
        if (!CommunicationRules.hasText(requestId)
                || !CommunicationRules.isValidKeywords(keywords)
                || savedPhrases == null)
        {
            return new Suggestion[0];
        }

        int capacity = Math.min(MAX_FALLBACK_CHOICES, savedPhrases.length);
        Phrase[] matches = new Phrase[capacity];
        int[] scores = new int[capacity];
        long[] times = new long[capacity];
        int count = 0;

        for (int i = 0; i < savedPhrases.length; i++)
        {
            Phrase phrase = savedPhrases[i];
            if (phrase == null
                    || !CommunicationRules.hasText(phrase.getPhraseId())
                    || !CommunicationRules.isValidSentence(phrase.getConfirmedText()))
            {
                continue;
            }

            int score = keywordOverlap(keywords, phrase.getKeywords());
            if (score > 0)
            {
                count = insertPhrase(matches, scores, times, count, phrase, score);
            }
        }

        Suggestion[] result = new Suggestion[count];
        for (int i = 0; i < count; i++)
        {
            Phrase phrase = matches[i];
            result[i] = new Suggestion(
                    phrase.getPhraseId(),
                    requestId.trim(),
                    phrase.getConfirmedText().trim(),
                    "SAVED");
        }
        return result;
    }

    /** Requires one to three distinct, nonempty candidate sentences (D11; was exactly three). */
    public boolean isValidCandidateSet(Suggestion[] candidates)
    {
        if (candidates == null || candidates.length < 1 || candidates.length > 3)
        {
            return false;
        }

        for (int i = 0; i < candidates.length; i++)
        {
            if (candidates[i] == null
                    || !CommunicationRules.isValidSentence(candidates[i].getText()))
            {
                return false;
            }

            for (int j = 0; j < i; j++)
            {
                if (candidates[i].getText().trim()
                        .equalsIgnoreCase(candidates[j].getText().trim()))
                {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Drops an AI sentence that shares no word with the keywords, but only when another
     * sentence does share words (decision D11). This removes the "random" odd one out
     * without ever emptying the list. Translations (for example Malay keywords and an
     * English sentence) cannot be checked by word overlap, so they are kept.
     */
    public String[] keepOnTopic(String[] texts, String keywords)
    {
        if (texts == null || !CommunicationRules.isValidKeywords(keywords))
        {
            return texts;
        }
        boolean[] onTopic = new boolean[texts.length];
        int kept = 0;
        for (int i = 0; i < texts.length; i++)
        {
            onTopic[i] = sharesWords(keywords, texts[i]);
            if (onTopic[i])
            {
                kept++;
            }
        }
        if (kept == 0 || kept == texts.length)
        {
            return texts;
        }
        String[] result = new String[kept];
        int next = 0;
        for (int i = 0; i < texts.length; i++)
        {
            if (onTopic[i])
            {
                result[next] = texts[i];
                next++;
            }
        }
        return result;
    }

    private boolean sharesWords(String keywords, String sentence)
    {
        if (sentence == null)
        {
            return false;
        }
        boolean chineseKeywords = hasChinese(keywords);
        if (chineseKeywords != hasChinese(sentence))
        {
            return true; // different writing systems: a translation, so overlap cannot be judged
        }
        String[] keyWords = words(keywords);
        String[] sentenceWords = words(sentence);
        for (int i = 0; i < keyWords.length; i++)
        {
            String key = keyWords[i];
            if (hasChinese(key))
            {
                if (sentence.contains(key) || (key.length() > 1 && sentence.contains(key.substring(0, 2))))
                {
                    return true;
                }
                continue;
            }
            if (key.length() < 3 || isStopWord(key))
            {
                continue;
            }
            for (int j = 0; j < sentenceWords.length; j++)
            {
                String word = sentenceWords[j];
                if (word.equals(key) || (key.length() >= 4 && word.length() >= 4
                        && word.substring(0, 4).equals(key.substring(0, 4))))
                {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isStopWord(String word)
    {
        String[] stop = {"the", "and", "for", "you", "can", "want", "nak", "mau", "mahu", "saya", "please", "lah", "with", "dengan"};
        for (int i = 0; i < stop.length; i++)
        {
            if (stop[i].equals(word))
            {
                return true;
            }
        }
        return false;
    }

    private boolean hasChinese(String text)
    {
        for (int i = 0; i < text.length(); i++)
        {
            if (Character.UnicodeScript.of(text.charAt(i)) == Character.UnicodeScript.HAN)
            {
                return true;
            }
        }
        return false;
    }

    /** Counts distinct request keywords that also appear in a saved phrase. */
    private int keywordOverlap(String request, String saved)
    {
        if (!CommunicationRules.hasText(saved))
        {
            return 0;
        }

        String[] requestWords = words(request);
        String[] savedWords = words(saved);
        int matches = 0;

        for (int i = 0; i < requestWords.length; i++)
        {
            boolean seenBefore = false;
            for (int p = 0; p < i; p++)
            {
                if (requestWords[i].equals(requestWords[p]))
                {
                    seenBefore = true;
                    break;
                }
            }
            if (seenBefore)
            {
                continue;
            }

            for (int j = 0; j < savedWords.length; j++)
            {
                if (requestWords[i].equals(savedWords[j]))
                {
                    matches++;
                    break;
                }
            }
        }
        return matches;
    }

    /** Keeps the highest-overlap phrases first; newer phrases break ties. */
    private int insertPhrase(Phrase[] phrases, int[] scores, long[] times,
                             int count, Phrase phrase, int score)
    {
        int position = 0;
        while (position < count
                && (scores[position] > score
                    || (scores[position] == score
                        && times[position] >= phrase.getCreatedAt())))
        {
            position++;
        }

        if (position >= phrases.length)
        {
            return count;
        }

        int newCount = Math.min(count + 1, phrases.length);
        for (int i = newCount - 1; i > position; i--)
        {
            phrases[i] = phrases[i - 1];
            scores[i] = scores[i - 1];
            times[i] = times[i - 1];
        }
        phrases[position] = phrase;
        scores[position] = score;
        times[position] = phrase.getCreatedAt();
        return newCount;
    }

    private String[] words(String text)
    {
        String normalized = text.toLowerCase(Locale.ROOT);
        String[] temporary = new String[normalized.length() + 1];
        int count = 0;
        int start = -1;

        for (int i = 0; i <= normalized.length(); i++)
        {
            boolean wordCharacter = i < normalized.length()
                    && Character.isLetterOrDigit(normalized.charAt(i));

            if (wordCharacter && start < 0)
            {
                start = i;
            }
            else if (!wordCharacter && start >= 0)
            {
                temporary[count] = normalized.substring(start, i);
                count++;
                start = -1;
            }
        }

        String[] result = new String[count];
        for (int i = 0; i < count; i++)
        {
            result[i] = temporary[i];
        }
        return result;
    }
}
