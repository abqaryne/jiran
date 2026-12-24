package com.jiran.app.ui.contract;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.text.format.Formatter;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.jiran.app.R;
import com.jiran.app.data.ContractCheckRepository;
import com.jiran.app.domain.contract.ContractFile;
import com.jiran.app.domain.contract.ContractProblem;
import java.io.IOException;

/** Shared wiring for the two Contract check screens: the activity-scoped ViewModel, file details and texts. */
final class ContractUi {
    private ContractUi() { }

    static ContractCheckViewModel viewModel(Fragment owner, ContractCheckRepository repository) {
        return new ViewModelProvider(owner.requireActivity(), new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new ContractCheckViewModel(repository);
            }
        }).get(ContractCheckViewModel.class);
    }

    /** Reads name, type and size of a picked file; the bytes stay on the phone until the check sends them. */
    static ContractFile describe(Context context, Uri uri, String fallbackName) {
        ContentResolver resolver = context.getContentResolver();
        String name = fallbackName;
        long size = -1;
        String type;
        try (Cursor cursor = resolver.query(uri, new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE},
                null, null, null)) {
            type = resolver.getType(uri);
            if (cursor != null && cursor.moveToFirst()) {
                int nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                int sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (nameColumn >= 0 && !cursor.isNull(nameColumn)) {
                    name = cursor.getString(nameColumn);
                }
                if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) {
                    size = cursor.getLong(sizeColumn);
                }
            }
        } catch (SecurityException | IllegalArgumentException error) {
            return new ContractFile(uri.toString(), name, null, -1, 0);
        }
        boolean countPages = "application/pdf".equals(type) && size > 0 && size <= ContractFile.MAX_BYTES;
        return new ContractFile(uri.toString(), name, type, size, countPages ? pages(resolver, uri) : 0);
    }

    /** Page count for the "PDF · 2.1 MB · 9 pages" line; 0 when the PDF cannot be opened. */
    private static int pages(ContentResolver resolver, Uri uri) {
        try (ParcelFileDescriptor descriptor = resolver.openFileDescriptor(uri, "r")) {
            if (descriptor == null) {
                return 0;
            }
            try (PdfRenderer renderer = new PdfRenderer(descriptor)) {
                return renderer.getPageCount();
            }
        } catch (IOException | SecurityException | IllegalArgumentException error) {
            return 0;
        }
    }

    /** "PDF · 2.1 MB · 9 pages", "Photo · 1.2 MB". */
    static String meta(Context context, ContractFile file) {
        String kind = context.getString(file.kind() == ContractFile.Kind.PHOTO
                ? R.string.contract_upload_kind_photo : R.string.contract_upload_kind_pdf);
        String text = context.getString(R.string.contract_upload_meta, kind,
                Formatter.formatShortFileSize(context, Math.max(0, file.sizeBytes)));
        if (file.pages > 0) {
            text = context.getString(R.string.contract_upload_meta, text,
                    context.getResources().getQuantityString(R.plurals.contract_upload_pages, file.pages, file.pages));
        }
        return text;
    }

    /** Banner text for a file refused before upload. */
    @StringRes
    static int fileProblem(ContractProblem problem) {
        if (problem == ContractProblem.TOO_LARGE) {
            return R.string.contract_upload_too_large;
        }
        if (problem == ContractProblem.WRONG_TYPE) {
            return R.string.contract_upload_wrong_type;
        }
        return R.string.contract_upload_unreadable;
    }

    /** Error state title. */
    @StringRes
    static int errorTitle(ContractProblem problem) {
        switch (problem == null ? ContractProblem.UNAVAILABLE : problem) {
            case NOT_A_SAMPLE:
                return R.string.contract_error_not_sample_title;
            case UNCHECKED_OUTPUT:
                return R.string.contract_error_unchecked_title;
            case INVALID_INPUT:
            case TOO_LARGE:
            case WRONG_TYPE:
                return R.string.contract_error_invalid_title;
            default:
                return R.string.contract_error_unavailable_title;
        }
    }

    /** Error state help line. */
    @StringRes
    static int errorMessage(ContractProblem problem) {
        switch (problem == null ? ContractProblem.UNAVAILABLE : problem) {
            case NOT_A_SAMPLE:
                return R.string.contract_error_not_sample_message;
            case UNCHECKED_OUTPUT:
                return R.string.contract_error_unchecked_message;
            case INVALID_INPUT:
            case TOO_LARGE:
            case WRONG_TYPE:
                return R.string.contract_error_invalid_message;
            default:
                return R.string.contract_error_unavailable_message;
        }
    }

    /** "Try again" helps only when the same file may work next time; otherwise pick another file. */
    static boolean retryHelps(ContractProblem problem) {
        return problem == null || problem == ContractProblem.UNAVAILABLE || problem == ContractProblem.UNCHECKED_OUTPUT;
    }
}
