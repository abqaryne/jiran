package com.jiran.app.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.jiran.app.databinding.FragmentHomeBinding;

/** Home tab. Placeholder until the feature is built; it only links to My listing, Messages and Profile for now. */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        binding.myListing.setOnClickListener(button -> androidx.navigation.fragment.NavHostFragment
                .findNavController(this).navigate(com.jiran.app.R.id.myListingFragment));
        binding.messages.setOnClickListener(button -> androidx.navigation.fragment.NavHostFragment
                .findNavController(this).navigate(com.jiran.app.R.id.messagesFragment));
        binding.profile.setOnClickListener(button -> androidx.navigation.fragment.NavHostFragment
                .findNavController(this).navigate(com.jiran.app.R.id.profileFragment));
        return binding.getRoot();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
