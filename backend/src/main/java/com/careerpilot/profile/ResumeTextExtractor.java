package com.careerpilot.profile;

import com.careerpilot.common.InvalidFileException;
import java.io.IOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/**
 * PDFBox ile PDF'ten metin çıkarır. Taranmış (image-based) PDF'lerde OCR uygulanmaz
 * (kapsam dışı) — bu durumda {@link #extract} boş/çok kısa bir sonuç döner ve çağıran
 * taraf (ResumeService) bunu "okunamadı, manuel giriş gerekli" olarak işaretler.
 */
@Component
public class ResumeTextExtractor {

    /** Bu uzunluğun altındaki çıktı, okunamayan/taranmış bir PDF olarak kabul edilir. */
    private static final int MIN_READABLE_LENGTH = 20;

    public ExtractionResult extract(byte[] pdfBytes) {
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            if (document.isEncrypted()) {
                throw new InvalidFileException("Encrypted PDF files are not supported");
            }
            String text = new PDFTextStripper().getText(document);
            boolean readable = text != null && text.trim().length() >= MIN_READABLE_LENGTH;
            return new ExtractionResult(readable, readable ? text.trim() : null);
        } catch (InvalidFileException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw new InvalidFileException("The file is not a valid, readable PDF");
        }
    }

    public record ExtractionResult(boolean readable, String text) {
    }
}
