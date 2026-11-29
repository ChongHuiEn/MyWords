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

    /** Requires exactly three distinct, nonempty candidate sentences. */
    public boolean isValidCandidateSet(Suggestion[] candidates)
    {
        if (candidates == null || candidates.length != 3)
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
