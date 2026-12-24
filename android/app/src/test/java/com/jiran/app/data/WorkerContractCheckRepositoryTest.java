package com.jiran.app.data;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.jiran.app.domain.contract.ContractProblem;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.junit.Test;

public class WorkerContractCheckRepositoryTest {

    @Test
    public void aRefusedSessionGoesBackToSignInAndTheRestCanBeTriedAgain() {
        assertEquals(ContractProblem.SIGN_IN_REQUIRED, WorkerContractCheckRepository.problem(WorkerApi.Problem.AUTH));
        assertEquals(ContractProblem.SIGN_IN_REQUIRED, WorkerContractCheckRepository.problem(WorkerApi.Problem.DENIED));
        for (WorkerApi.Problem problem : new WorkerApi.Problem[] {WorkerApi.Problem.UNAVAILABLE, WorkerApi.Problem.NETWORK,
            WorkerApi.Problem.LIMIT, WorkerApi.Problem.CONFLICT, WorkerApi.Problem.NOT_CONFIGURED}) {
            assertEquals(ContractProblem.UNAVAILABLE, WorkerContractCheckRepository.problem(problem));
        }
    }

    @Test
    public void aHugePhotoIsMadeSmallerBeforeItIsReadIntoMemory() {
        assertEquals(1, ContractPhotoReader.sampleSize(4000, 3000));
        assertEquals(2, ContractPhotoReader.sampleSize(8000, 6000));
        assertEquals(16, ContractPhotoReader.sampleSize(50000, 50000));
    }

    @Test
    public void aFileLargerThanAnySampleIsNotReadFurtherOrSent() throws IOException {
        int most = WorkerContractCheckRepository.MAX_SAMPLE_BYTES;
        byte[] largest = new byte[most];
        assertArrayEquals(largest, WorkerContractCheckRepository.readSample(new ByteArrayInputStream(largest)));
        assertNull(WorkerContractCheckRepository.readSample(new ByteArrayInputStream(new byte[most + 1])));
    }
}
