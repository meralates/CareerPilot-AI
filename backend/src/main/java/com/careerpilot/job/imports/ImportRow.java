package com.careerpilot.job.imports;

import java.util.Map;

/** Dosyadan okunmuş ham satır: 1 tabanlı satır numarası + alan adı (küçük harf) → değer. */
record ImportRow(int rowNumber, Map<String, String> fields) {
}
