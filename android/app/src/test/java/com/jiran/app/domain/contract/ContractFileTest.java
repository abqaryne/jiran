package com.jiran.app.domain.contract;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** E8.3: a PDF or a photo, at most 5 MB (task file Constraints). */
public final class ContractFileTest {

    private static ContractFile file(String type, long size) {
        return new ContractFile("content://sample", "Sample.pdf", type, size, 0);
    }

    @Test
    public void acceptsAPdfAndCameraOrGalleryPhotos() {
        assertEquals(ContractFile.Kind.PDF, file("application/pdf", 10).kind());
        assertEquals(ContractFile.Kind.PHOTO, file("image/jpeg", 10).kind());
        assertEquals(ContractFile.Kind.PHOTO, file("IMAGE/PNG", 10).kind());
        assertNull(file("application/pdf", 10).problem());
    }

    @Test
    public void refusesOtherTypes() {
        assertEquals(ContractProblem.WRONG_TYPE, file("application/msword", 10).problem());
        assertEquals(ContractProblem.WRONG_TYPE, file(null, 10).problem());
    }

    @Test
    public void allowsExactlyFiveMegabytesAndRefusesOneByteMore() {
        assertNull(file("application/pdf", ContractFile.MAX_BYTES).problem());
        assertEquals(ContractProblem.TOO_LARGE, file("application/pdf", ContractFile.MAX_BYTES + 1).problem());
    }

    @Test
    public void refusesAnEmptyOrUnknownSizeFile() {
        assertEquals(ContractProblem.INVALID_INPUT, file("image/jpeg", 0).problem());
        assertEquals(ContractProblem.INVALID_INPUT, file("image/jpeg", -1).problem());
    }
}
