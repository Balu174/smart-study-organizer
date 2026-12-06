package com.smartstudy.companion.service;

import java.util.function.Consumer;

/**
 * Passes streamed text through but holds back the optional trailing {@code <actions>…</actions>} line so the student
 * never sees raw tag text. Keeps a short tail while the text could still be the start of the tag.
 */
final class ActionTagFilter {

    static final String OPEN = "<actions>";
    private final Consumer<String> out;
    private final StringBuilder pending = new StringBuilder();
    private boolean inTag;

    ActionTagFilter(Consumer<String> out) {
        this.out = out;
    }

    void accept(String piece) {
        if (inTag) {
            return;
        }
        pending.append(piece);
        int at = pending.indexOf(OPEN);
        if (at >= 0) {
            emit(pending.substring(0, at).stripTrailing());
            pending.setLength(0);
            inTag = true;
            return;
        }
        int keep = 0;
        for (int k = Math.min(OPEN.length() - 1, pending.length()); k > 0; k--) {
            if (OPEN.startsWith(pending.substring(pending.length() - k))) {
                keep = k;
                break;
            }
        }
        emit(pending.substring(0, pending.length() - keep));
        pending.delete(0, pending.length() - keep);
    }

    void finish() {
        if (!inTag) {
            emit(pending.toString());
        }
        pending.setLength(0);
    }

    private void emit(String s) {
        if (!s.isEmpty()) {
            out.accept(s);
        }
    }
}
