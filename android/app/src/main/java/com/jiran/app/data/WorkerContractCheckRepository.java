package com.jiran.app.data;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.jiran.app.domain.contract.ContractFile;
import com.jiran.app.domain.contract.ContractProblem;
import com.jiran.app.domain.contract.ContractResult;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Checks an agreement with {@code POST /contract-checks} of the Worker. A PDF is sent as it is. A photo is read on the
 * phone ({@link ContractPhotoReader}) and only its text is sent. The Worker accepts the team's samples only (ADR-0011).
 * {@link #delete} goes to Firestore: Rules let only the uploader delete {@code contractChecks/{checkId}} (schema 2.14).
 */
public final class WorkerContractCheckRepository implements ContractCheckRepository {

    /** The Worker's own limit. A larger file cannot be a sample, so it stays on the phone. */
    static final int MAX_SAMPLE_BYTES = 64 * 1024;
    private static final String PATH = "/contract-checks";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private final Context context;

    public WorkerContractCheckRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public void check(ContractFile file, Callback<ContractResult> callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || !user.isEmailVerified()) {
            callback.failure(ContractProblem.SIGN_IN_REQUIRED);
            return;
        }
        ContractProblem refused = file.problem();
        if (refused != null) {
            callback.failure(refused);
            return;
        }
        Uri uri = Uri.parse(file.uri);
        if (file.kind() == ContractFile.Kind.PHOTO) {
            ContractPhotoReader.read(context, uri, new ContractPhotoReader.Callback() {
                @Override
                public void read(String text) {
                    send(text.getBytes(StandardCharsets.UTF_8), "text/plain; charset=utf-8", callback);
                }

                @Override
                public void unreadable() {
                    callback.failure(ContractProblem.INVALID_INPUT);
                }
            });
            return;
        }
        Handler main = new Handler(Looper.getMainLooper());
        IO.execute(() -> {
            try (InputStream input = context.getContentResolver().openInputStream(uri)) {
                if (input == null) {
                    throw new FileNotFoundException();
                }
                byte[] pdf = readSample(input);
                main.post(() -> send(pdf, "application/pdf", callback));
            } catch (IOException | SecurityException error) {
                main.post(() -> callback.failure(ContractProblem.INVALID_INPUT));
            }
        });
    }

    private static void send(byte[] sample, String type, Callback<ContractResult> callback) {
        if (sample == null || sample.length > MAX_SAMPLE_BYTES) {
            callback.failure(ContractProblem.NOT_A_SAMPLE);
            return;
        }
        WorkerApi.post(PATH, sample, type, payload -> ContractResult.parse((Map<String, ?>) payload),
                new WorkerApi.Callback<ContractResult.Outcome>() {
                    @Override
                    public void success(ContractResult.Outcome outcome) {
                        if (outcome.problem != null) {
                            callback.failure(outcome.problem);
                        } else {
                            callback.success(outcome.result);
                        }
                    }

                    @Override
                    public void failure(WorkerApi.Problem problem) {
                        callback.failure(problem(problem));
                    }
                });
    }

    /** DENIED here means that the email address is not verified on the server's side. */
    static ContractProblem problem(WorkerApi.Problem problem) {
        return problem == WorkerApi.Problem.AUTH || problem == WorkerApi.Problem.DENIED
                ? ContractProblem.SIGN_IN_REQUIRED : ContractProblem.UNAVAILABLE;
    }

    /** The bytes, or null when there are more than a sample can have. */
    static byte[] readSample(InputStream input) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (bytes.size() + count > MAX_SAMPLE_BYTES) {
                return null;
            }
            bytes.write(buffer, 0, count);
        }
        return bytes.toByteArray();
    }

    @Override
    public void delete(String checkId, Callback<Void> callback) {
        if (checkId == null || checkId.isEmpty()) {
            callback.success(null);
            return;
        }
        if (!checkId.matches("[A-Za-z0-9_-]{1,128}")) {
            callback.failure(ContractProblem.INVALID_INPUT);
            return;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.failure(ContractProblem.SIGN_IN_REQUIRED);
            return;
        }
        FirebaseFirestore.getInstance().collection("contractChecks").document(checkId).delete()
                .addOnSuccessListener(ignored -> callback.success(null))
                .addOnFailureListener(error -> callback.failure(ContractProblem.UNAVAILABLE));
    }
}
