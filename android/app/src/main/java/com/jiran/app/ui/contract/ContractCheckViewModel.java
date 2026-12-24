package com.jiran.app.ui.contract;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.ContractCheckRepository;
import com.jiran.app.domain.contract.ContractFile;
import com.jiran.app.domain.contract.ContractProblem;
import com.jiran.app.domain.contract.ContractResult;

/**
 * E8.3 Contract check (FR6.2). Shared by the upload and result screens (activity scope): the upload screen picks
 * and checks the file, the result screen shows the check and deletes it. Levels and summaries are shown as the
 * server returned them; nothing here changes or makes up a result.
 */
public final class ContractCheckViewModel extends ViewModel {

    /** The upload screen: nothing picked, a file that cannot be sent, or a file ready to check. */
    public enum FileState { NONE, REJECTED, READY }

    /** The result screen. */
    public enum State { IDLE, LOADING, RESULT, EMPTY, ERROR, DELETING, DELETED, AUTH }

    /** One-time messages for a snackbar. */
    public enum Notice { NONE, DELETE_FAILED }

    private final ContractCheckRepository repository;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private ContractFile file;
    private State state = State.IDLE;
    private ContractResult result;
    private ContractProblem problem;
    private Notice notice = Notice.NONE;
    /** Bumped on every new check, so an answer to an older request is ignored. */
    private int request;

    public ContractCheckViewModel(ContractCheckRepository repository) {
        this.repository = repository;
    }

    public LiveData<Integer> changes() {
        return changes;
    }

    public ContractFile file() {
        return file;
    }

    public State state() {
        return state;
    }

    public ContractResult result() {
        return result;
    }

    /** Why the file was refused (upload screen) or why the check failed (result screen). */
    public ContractProblem problem() {
        return file != null && file.problem() != null ? file.problem() : problem;
    }

    public FileState fileState() {
        if (file == null) {
            return FileState.NONE;
        }
        return file.problem() == null ? FileState.READY : FileState.REJECTED;
    }

    /** "Check contract" works only for a file that passes the type and size check, and not twice at once. */
    public boolean canCheck() {
        return fileState() == FileState.READY && state != State.LOADING && state != State.DELETING;
    }

    public Notice takeNotice() {
        Notice value = notice;
        notice = Notice.NONE;
        return value;
    }

    /** A fresh visit to the upload screen starts empty, so an earlier check never shows again. */
    public void reset() {
        request++;
        file = null;
        result = null;
        problem = null;
        notice = Notice.NONE;
        state = State.IDLE;
        changed();
    }

    /** A new pick replaces the old file and clears any earlier result on this screen. */
    public void choose(ContractFile picked) {
        if (state == State.LOADING || state == State.DELETING) {
            return;
        }
        file = picked;
        result = null;
        problem = null;
        state = State.IDLE;
        changed();
    }

    /** Sends the file. Returns false (and does nothing) when the file cannot be sent. */
    public boolean check() {
        if (!canCheck()) {
            return false;
        }
        int mine = ++request;
        state = State.LOADING;
        result = null;
        problem = null;
        changed();
        repository.check(file, new ContractCheckRepository.Callback<ContractResult>() {
            @Override
            public void success(ContractResult value) {
                if (mine != request) {
                    return;
                }
                result = value;
                state = value.isEmpty() ? State.EMPTY : State.RESULT;
                changed();
            }

            @Override
            public void failure(ContractProblem value) {
                if (mine != request) {
                    return;
                }
                problem = value;
                if (value == ContractProblem.SIGN_IN_REQUIRED) {
                    file = null;
                }
                state = value == ContractProblem.SIGN_IN_REQUIRED ? State.AUTH : State.ERROR;
                changed();
            }
        });
        return true;
    }

    /** "Try again" on the error state: the same file again. */
    public void retry() {
        if (state == State.ERROR) {
            check();
        }
    }

    /** "Delete file now": the student's own result goes at once; the file was never kept. */
    public void delete() {
        if (state != State.RESULT && state != State.EMPTY) {
            return;
        }
        int mine = ++request;
        State before = state;
        state = State.DELETING;
        changed();
        String checkId = result == null ? "" : result.checkId;
        repository.delete(checkId, new ContractCheckRepository.Callback<Void>() {
            @Override
            public void success(Void value) {
                if (mine != request) {
                    return;
                }
                result = null;
                file = null;
                state = State.DELETED;
                changed();
            }

            @Override
            public void failure(ContractProblem value) {
                if (mine != request) {
                    return;
                }
                if (value == ContractProblem.SIGN_IN_REQUIRED) {
                    file = null;
                    result = null;
                    state = State.AUTH;
                    changed();
                    return;
                }
                state = before;
                notice = Notice.DELETE_FAILED;
                changed();
            }
        });
    }

    private void changed() {
        Integer count = changes.getValue();
        changes.setValue(count == null ? 1 : count + 1);
    }
}
