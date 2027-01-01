package org.telegram.ui.maktub.feed;

import android.text.TextUtils;

import org.telegram.messenger.MessageObject;
import org.telegram.messenger.utils.tlutils.TlUtils;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Arrays;

/** A poll as its page shows it. It is built anew from the message after every change; only the ticks live here. */
final class FeedPoll {

    static final class Answer {
        String text = "";
        ArrayList<TLRPC.MessageEntity> entities;
        byte[] option;
        int voters, percent;
        boolean chosen, correct;
        /** Picked in a poll of several answers, not voted for yet. */
        boolean ticked;
        /** Its vote is on the way. */
        boolean sending;
    }

    static final int UNKNOWN = -1;

    String question = "";
    ArrayList<TLRPC.MessageEntity> questionEntities;
    /** In the order of the chat, which may be the user's own. */
    final ArrayList<Answer> answers = new ArrayList<>();
    boolean quiz, multiple, anonymous, closed, hidden, open;
    int closeDate, total;
    boolean voted, results, restricted, sending;
    /** Retracting asks the server too. */
    boolean canRetract;
    String solution;
    ArrayList<TLRPC.MessageEntity> solutionEntities;
    /** An answer has a picture: the Feed does not show it and takes no votes. */
    boolean onlyInChannel;
    /** Something else that comes with the poll and that only the chat shows: a file, a place. */
    boolean attachment;

    /** The poll of the message, or null. {@code waiting}: what {@code SendMessagesHelper.isSendingVote} says. */
    static FeedPoll of(TLRPC.Message message, long userId, boolean restricted, byte[] waiting, FeedPoll before) {
        if (!(message.media instanceof TLRPC.TL_messageMediaPoll)) return null;
        final TLRPC.TL_messageMediaPoll media = (TLRPC.TL_messageMediaPoll) message.media;
        if (media.poll == null || media.results == null) return null;
        final TLRPC.Poll source = media.poll;
        final FeedPoll poll = new FeedPoll();
        poll.question = textOf(source.question);
        poll.questionEntities = source.question == null ? null : source.question.entities;
        poll.quiz = source.quiz;
        poll.multiple = source.multiple_choice;
        poll.anonymous = !source.public_voters;
        poll.closed = source.closed;
        poll.hidden = source.hide_results_until_close && !source.closed && !source.creator;
        poll.open = source.open_answers;
        poll.closeDate = source.close_date;
        poll.total = (media.results.flags & 4) != 0 ? media.results.total_voters : UNKNOWN;
        poll.restricted = restricted;
        poll.voted = MessageObject.isVoted(media);
        poll.canRetract = MessageObject.canUnvote(media) && !source.closed;

        TlUtils.calculateAnswerShuffleHash(source, userId);
        final ArrayList<TLRPC.PollAnswer> order = source.shuffled_answers != null ? source.shuffled_answers : source.answers;
        final int[] voters = new int[order.size()];
        for (int i = 0; i < voters.length; i++) {
            final TLRPC.PollAnswer from = order.get(i);
            final Answer answer = new Answer();
            answer.text = textOf(from.text);
            answer.entities = from.text == null ? null : from.text.entities;
            answer.option = from.option;
            final TLRPC.PollAnswerVoters result = MessageObject.getPollResult(media, from.option);
            if (result != null) {
                answer.chosen = result.chosen;
                answer.correct = result.correct;
                answer.voters = voters[i] = result.voters;
            }
            answer.sending = !poll.voted && contains(waiting, from.option);
            answer.ticked = poll.multiple && !poll.voted && !poll.closed && before != null && before.isTicked(from.option);
            poll.onlyInChannel |= from.media != null && !(from.media instanceof TLRPC.TL_messageMediaEmpty);
            poll.answers.add(answer);
        }
        // An empty list stands for a vote taken back, which is on the way only while there is a vote.
        poll.sending = waiting != null && (waiting.length == 0 ? poll.voted : !poll.voted);
        poll.results = FeedPollRules.showsResults(FeedPollRules.isKnown(voters, poll.total, poll.voted), poll.voted, poll.closed, restricted,
            source.hide_results_until_close, source.creator);
        if (poll.results) {
            final int[] percents = FeedPollRules.percents(voters, poll.total);
            for (int i = 0; i < percents.length; i++) poll.answers.get(i).percent = percents[i];
            if (!TextUtils.isEmpty(media.results.solution)) {
                poll.solution = media.results.solution;
                poll.solutionEntities = media.results.solution_entities;
            }
        }
        return poll;
    }

    private static String textOf(TLRPC.TL_textWithEntities text) {
        return text == null || text.text == null ? "" : text.text;
    }

    /** The app remembers the first byte of each answer it votes for. */
    private static boolean contains(byte[] waiting, byte[] option) {
        if (waiting == null || option == null || option.length == 0) return false;
        for (byte one : waiting) {
            if (one == option[0]) return true;
        }
        return false;
    }

    private boolean isTicked(byte[] option) {
        for (Answer answer : answers) {
            if (answer.ticked && Arrays.equals(answer.option, option)) return true;
        }
        return false;
    }

    ArrayList<byte[]> ticked() {
        final ArrayList<byte[]> options = new ArrayList<>();
        for (Answer answer : answers) {
            if (answer.ticked) options.add(answer.option);
        }
        return options;
    }

    boolean isOver(int now) {
        return FeedPollRules.isOver(closed, closeDate, now);
    }

    int onAnswer(boolean cut, int now) {
        return FeedPollRules.onAnswer(sending, onlyInChannel, cut, voted, isOver(now), restricted, multiple);
    }

    /** Votes can still be given, here or, when the Feed does not take them, in the channel. */
    boolean takesVotes(int now) {
        return !voted && !isOver(now) && !restricted;
    }
}
