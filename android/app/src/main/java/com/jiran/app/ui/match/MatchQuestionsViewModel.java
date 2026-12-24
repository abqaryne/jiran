package com.jiran.app.ui.match;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.domain.match.MatchAnswers;
import com.jiran.app.domain.profile.Ringgit;

/**
 * FR3.1 question flow. Each Next saves the whole answers map, so a draft can be left on any question and resumed;
 * nothing is required to leave. Retaking starts from the saved answers and the save replaces them.
 */
public final class MatchQuestionsViewModel extends ViewModel {
    public enum State { LOADING, READY, SAVING, LOAD_ERROR, SAVE_ERROR, DONE, CLOSED, AUTH }

    private final MatchProfileRepository repository;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private MatchAnswers answers = new MatchAnswers();
    private State state = State.LOADING;
    private int index;
    private boolean dirty;
    private boolean closeAfterSave;
    /** Something was saved since the questions opened. */
    private boolean saved;
    private String budgetMinText = "";
    private String budgetMaxText = "";

    public MatchQuestionsViewModel(MatchProfileRepository repository) {
        this.repository = repository;
        reload();
    }

    public LiveData<Integer> changes() { return changes; }
    public State state() { return state; }
    public int index() { return index; }
    public MatchAnswers answers() { return answers.copy(); }
    public String budgetMinText() { return budgetMinText; }
    public String budgetMaxText() { return budgetMaxText; }
    public boolean busy() { return state == State.LOADING || state == State.SAVING; }
    public boolean canNext() { return (state == State.READY || state == State.SAVE_ERROR) && answers.answered(index); }
    public boolean last() { return index == MatchAnswers.QUESTIONS - 1; }

    public void reload() {
        state = State.LOADING;
        changed();
        repository.load(new MatchProfileRepository.Callback<MatchProfileRepository.Loaded>() {
            @Override public void success(MatchProfileRepository.Loaded value) {
                answers = value.answers == null ? new MatchAnswers() : value.answers.copy();
                // Where to start comes from what the student answered, before the profile budget default.
                index = answers.complete() ? 0 : answers.resumeIndex();
                if (!MatchAnswers.validBudget(answers.budgetMinSen, answers.budgetMaxSen)
                        && MatchAnswers.validBudget(value.profileBudgetMinSen, value.profileBudgetMaxSen)) {
                    answers.budgetMinSen = value.profileBudgetMinSen;
                    answers.budgetMaxSen = value.profileBudgetMaxSen;
                }
                budgetMinText = answers.budgetMinSen == null ? "" : ringgit(answers.budgetMinSen);
                budgetMaxText = answers.budgetMaxSen == null ? "" : ringgit(answers.budgetMaxSen);
                dirty = false;
                state = State.READY;
                changed();
            }
            @Override public void failure(MatchProfileRepository.Problem problem) {
                state = problem == MatchProfileRepository.Problem.SIGN_IN_REQUIRED ? State.AUTH : State.LOAD_ERROR;
                changed();
            }
        });
    }

    public void sleep(MatchAnswers.Sleep choice) {
        if (!editable()) { return; }
        answers.sleep = choice.minutes;
        edited();
    }

    /** {@code value} is the stored 0 to 4; the screen shows it as 1 to 5. */
    public void scale(int value) {
        if (!editable() || !MatchAnswers.validScale(value)) { return; }
        if (index == 1) {
            answers.cleanliness = value;
        } else if (index == 2) {
            answers.noise = value;
        } else if (index == 3) {
            answers.cooking = value;
        } else {
            return;
        }
        edited();
    }

    public void yesNo(boolean value) {
        if (!editable()) { return; }
        if (index == 4) {
            answers.smoking = value;
        } else if (index == 5) {
            answers.pets = value;
        } else {
            return;
        }
        edited();
    }

    public void budget(String min, String max) {
        if (!editable()) { return; }
        budgetMinText = min == null ? "" : min;
        budgetMaxText = max == null ? "" : max;
        Long minSen = Ringgit.toSen(budgetMinText);
        Long maxSen = Ringgit.toSen(budgetMaxText);
        if (MatchAnswers.validBudget(minSen, maxSen)) {
            answers.budgetMinSen = minSen;
            answers.budgetMaxSen = maxSen;
        } else {
            answers.budgetMinSen = null;
            answers.budgetMaxSen = null;
        }
        edited();
    }

    /** Only shown when both fields hold a number but the range is wrong (min above max, or zero). */
    public boolean budgetRangeError() {
        Long minSen = Ringgit.toSen(budgetMinText);
        Long maxSen = Ringgit.toSen(budgetMaxText);
        return minSen != null && maxSen != null && !MatchAnswers.validBudget(minSen, maxSen);
    }

    public void next() {
        if (!canNext()) { return; }
        closeAfterSave = false;
        save();
    }

    public void back() {
        if (busy() || index == 0) { return; }
        index--;
        if (state == State.SAVE_ERROR) { state = State.READY; }
        changed();
    }

    /** Leaving keeps a draft: unsaved answers are saved first, and a failed save keeps the student here. */
    public void close() {
        if (busy()) { return; }
        if (!dirty) {
            leave(State.CLOSED);
            changed();
            return;
        }
        closeAfterSave = true;
        save();
    }

    private void save() {
        state = State.SAVING;
        changed();
        repository.save(answers.copy(), new MatchProfileRepository.Callback<Void>() {
            @Override public void success(Void ignored) {
                dirty = false;
                saved = true;
                if (closeAfterSave) {
                    leave(State.CLOSED);
                } else if (last()) {
                    leave(State.DONE);
                } else {
                    index++;
                    state = State.READY;
                }
                changed();
            }
            @Override public void failure(MatchProfileRepository.Problem problem) {
                state = problem == MatchProfileRepository.Problem.SIGN_IN_REQUIRED ? State.AUTH : State.SAVE_ERROR;
                changed();
            }
        });
    }

    /** One score update when the student leaves, not one for each question of a retake. */
    private void leave(State end) {
        state = end;
        if (saved && answers.complete()) { repository.answersFinished(); }
    }

    private boolean editable() { return state == State.READY || state == State.SAVE_ERROR; }

    private void edited() {
        dirty = true;
        if (state == State.SAVE_ERROR) { state = State.READY; }
        changed();
    }

    private void changed() { changes.setValue(changes.getValue() + 1); }

    private static String ringgit(long sen) {
        return sen % 100 == 0 ? String.valueOf(sen / 100) : new java.math.BigDecimal(sen).movePointLeft(2).toPlainString();
    }
}
