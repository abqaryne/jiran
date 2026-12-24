package com.jiran.app.ui.contract;

import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.jiran.app.R;
import com.jiran.app.data.ContractCheckRepository;
import com.jiran.app.data.WorkerContractCheckRepository;
import com.jiran.app.databinding.FragmentContractUploadBinding;
import com.jiran.app.domain.contract.ContractFile;
import com.jiran.app.ui.common.JiranSnackbar;
import java.io.File;

/**
 * E8.3 "Contract check · Upload" (Figma 31:562, FR6.2). Opened only through {@link ContractCheckEntry}: from a
 * Connection chat or from Profile, never from a Listing. The student picks a PDF or takes a photo (at most 5 MB);
 * the photo stays in the app cache and is deleted when the check flow closes.
 */
public class ContractUploadFragment extends Fragment {

    private static final String PHOTO_DIR = "contract";
    private static final String PHOTO_NAME = "agreement.jpg";
    private static final String[] TYPES = {"application/pdf", "image/jpeg", "image/png"};

    private FragmentContractUploadBinding binding;
    private ContractCheckViewModel model;
    private ActivityResultLauncher<String[]> pickFile;
    private ActivityResultLauncher<Uri> takePhoto;

    protected ContractCheckRepository createRepository() {
        return new WorkerContractCheckRepository(requireContext());
    }

    protected void openResult() {
        NavHostFragment.findNavController(this).navigate(R.id.contractResultFragment, getArguments());
    }

    @Override
    public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = ContractUi.viewModel(this, createRepository());
        pickFile = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri != null) {
                model.choose(ContractUi.describe(requireContext(), uri, getString(R.string.contract_upload_no_file)));
            }
        });
        takePhoto = registerForActivityResult(new ActivityResultContracts.TakePicture(), saved -> {
            // The address comes from the fixed file name, so a photo survives when Android closes the app meanwhile.
            File photo = photoFile();
            if (Boolean.TRUE.equals(saved) && photo.length() > 0) {
                model.choose(new ContractFile(photoUri(photo).toString(), getString(R.string.contract_upload_photo_name),
                        "image/jpeg", photo.length(), 0));
            }
        });
        if (state == null) {
            model.reset();
            ContractFile shared = sharedFile();
            if (shared != null) {
                model.choose(shared);
            }
        }
    }

    /** The agreement the Host shared in the chat, picked in advance; null when the student picks one. */
    @Nullable
    protected ContractFile sharedFile() {
        String shared = getArguments() == null ? null : getArguments().getString(ContractCheckEntry.ARG_FILE);
        return shared == null ? null
                : ContractUi.describe(requireContext(), Uri.parse(shared), getString(R.string.contract_upload_no_file));
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentContractUploadBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        String sharer = getArguments() == null ? null : getArguments().getString(ContractCheckEntry.ARG_SHARER);
        binding.contractUploadBody.setText(ContractCheckEntry.source(getArguments()) == ContractCheckEntry.Source.CHAT_SHARED
                && sharer != null ? getString(R.string.contract_upload_body_shared, sharer)
                : getString(R.string.contract_upload_body_own));
        binding.contractUploadPrivate.setIcon(R.drawable.ic_lock);
        binding.contractUploadClose.setOnClickListener(button ->
                requireActivity().getOnBackPressedDispatcher().onBackPressed());
        binding.contractUploadDrop.setOnClickListener(area -> pickFile.launch(TYPES));
        binding.contractUploadChoose.setOnClickListener(button -> pickFile.launch(TYPES));
        binding.contractUploadPhoto.setOnClickListener(button -> launchCamera());
        binding.contractUploadCheck.setOnClickListener(button -> {
            if (model.check()) {
                openResult();
            }
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            target.setPadding(0, bars.top, 0, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
    }

    private void render() {
        if (binding == null) {
            return;
        }
        ContractFile file = model.file();
        ContractCheckViewModel.FileState fileState = model.fileState();
        if (file == null) {
            binding.contractUploadFileName.setText(R.string.contract_upload_no_file);
            binding.contractUploadFileMeta.setText(R.string.contract_upload_no_file_meta);
        } else {
            binding.contractUploadFileName.setText(file.name);
            binding.contractUploadFileMeta.setText(file.kind() == ContractFile.Kind.OTHER || file.sizeBytes <= 0
                    ? "" : ContractUi.meta(requireContext(), file));
        }
        boolean rejected = fileState == ContractCheckViewModel.FileState.REJECTED;
        binding.contractUploadFileError.setVisibility(rejected ? View.VISIBLE : View.GONE);
        if (rejected) {
            binding.contractUploadFileError.setText(getString(ContractUi.fileProblem(model.problem())));
        }
        binding.contractUploadCheck.setEnabled(model.canCheck());
    }

    private void launchCamera() {
        File photo = photoFile();
        File folder = photo.getParentFile();
        if (folder != null && !folder.exists() && !folder.mkdirs()) {
            JiranSnackbar.make(binding.getRoot(), getString(R.string.contract_upload_unreadable)).show();
            return;
        }
        try {
            takePhoto.launch(photoUri(photo));
        } catch (ActivityNotFoundException error) {
            JiranSnackbar.make(binding.getRoot(), getString(R.string.contract_upload_no_camera)).show();
        }
    }

    private Uri photoUri(File photo) {
        return FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".contractfiles", photo);
    }

    private File photoFile() {
        return new File(new File(requireContext().getCacheDir(), PHOTO_DIR), PHOTO_NAME);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        // The check flow is closing (not a rotation): the photo of the agreement must not stay on the phone.
        if (isRemoving() || (getActivity() != null && getActivity().isFinishing())) {
            model.reset();
            File photo = new File(new File(requireContext().getCacheDir(), PHOTO_DIR), PHOTO_NAME);
            if (photo.exists() && !photo.delete()) {
                photo.deleteOnExit();
            }
        }
    }
}
