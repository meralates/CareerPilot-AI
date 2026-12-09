package com.careerpilot.roadmap.dto;

/** Yeniden üretim açık onay ister: yalnızca dokunulmamış, bekleyen AI görevleri değiştirilir. */
public record RegenerateRequest(boolean confirmReplaceUntouched) {
}
