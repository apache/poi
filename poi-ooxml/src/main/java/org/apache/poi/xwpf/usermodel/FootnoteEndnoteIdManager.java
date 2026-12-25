/* ====================================================================
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
==================================================================== */
package org.apache.poi.xwpf.usermodel;

import java.math.BigInteger;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Manages IDs for footnotes and endnotes.
 * <p>Footnotes and endnotes are managed in separate parts but
 * represent a single namespace of IDs.</p>
 */
public class FootnoteEndnoteIdManager {

    private XWPFDocument document;

    // What the last call of nextId() found, for a next call after one more note was added:
    // the change counts of the lists of notes, the number of notes, the ids in use that were
    // not less than that number, and the id that was returned.
    private long lastChangeCount = -1;
    private int lastNoteCount;
    private Set<BigInteger> lastIdsFromNoteCount;
    private BigInteger lastId;

    public FootnoteEndnoteIdManager(XWPFDocument document) {
        this.document = document;
    }

    /**
     * Gets the next ID number: the lowest one that no footnote or endnote has and that is not
     * less than the number of footnotes and endnotes.
     *
     * @return ID number to use.
     */
    public BigInteger nextId() {
        final long changeCount = changeCount();
        final int noteCount = noteCount();
        final Set<BigInteger> idsFromNoteCount;
        if (changeCount >= 0 && lastChangeCount >= 0 && changeCount == lastChangeCount + 1
                && noteCount == lastNoteCount + 1 && isIdOfOneOfLastNotes(lastId)) {
            // One note was added since the last call, as when notes are created one after the
            // other, and the id that was returned is in use: the ids of the notes before the
            // new one are known. Reading the id of every note for every new note takes long
            // with many notes. The new note is the last of the footnotes or of the endnotes.
            idsFromNoteCount = lastIdsFromNoteCount;
            idsFromNoteCount.add(lastId);
            addIdOfLastNote(idsFromNoteCount, document.footnotes);
            addIdOfLastNote(idsFromNoteCount, document.endnotes);
        } else {
            idsFromNoteCount = new HashSet<>();
            final BigInteger from = BigInteger.valueOf(noteCount);
            for (XWPFAbstractFootnoteEndnote note : document.getFootnotes()) {
                addIdFrom(idsFromNoteCount, note.getId(), from);
            }
            for (XWPFAbstractFootnoteEndnote note : document.getEndnotes()) {
                addIdFrom(idsFromNoteCount, note.getId(), from);
            }
        }

        int cand = noteCount;
        BigInteger newId = BigInteger.valueOf(cand);
        while (idsFromNoteCount.contains(newId)) {
            cand++;
            newId = BigInteger.valueOf(cand);
        }

        lastChangeCount = changeCount;
        lastNoteCount = noteCount;
        lastIdsFromNoteCount = idsFromNoteCount;
        lastId = newId;
        return newId;
    }

    private static void addIdFrom(Set<BigInteger> ids, BigInteger id, BigInteger from) {
        if (id != null && id.compareTo(from) >= 0) {
            ids.add(id);
        }
    }

    /**
     * @return whether one of the last two footnotes or of the last two endnotes has the id: the
     *      note that the id was returned for is the last one, or the one before a note that
     *      was added since
     */
    private boolean isIdOfOneOfLastNotes(BigInteger id) {
        return isIdOfOneOfLastNotes(document.footnotes, id) || isIdOfOneOfLastNotes(document.endnotes, id);
    }

    private static boolean isIdOfOneOfLastNotes(XWPFAbstractFootnotesEndnotes notes, BigInteger id) {
        if (notes == null) {
            return false;
        }
        final List<XWPFAbstractFootnoteEndnote> list = notes.listFootnote;
        for (int i = list.size() - 1; i >= 0 && i >= list.size() - 2; i--) {
            if (id.equals(list.get(i).getId())) {
                return true;
            }
        }
        return false;
    }

    private static void addIdOfLastNote(Set<BigInteger> ids, XWPFAbstractFootnotesEndnotes notes) {
        if (notes != null && !notes.listFootnote.isEmpty()) {
            final BigInteger id = notes.listFootnote.get(notes.listFootnote.size() - 1).getId();
            if (id != null) {
                ids.add(id);
            }
        }
    }

    private int noteCount() {
        return (document.footnotes == null ? 0 : document.footnotes.listFootnote.size())
                + (document.endnotes == null ? 0 : document.endnotes.listFootnote.size());
    }

    /**
     * @return a number that goes up by one with each note that is added or removed,
     *      -1 if that isn't known
     */
    private long changeCount() {
        final int footnoteChanges = document.footnotes == null ? 0 : document.footnotes.changeCount();
        final int endnoteChanges = document.endnotes == null ? 0 : document.endnotes.changeCount();
        return footnoteChanges < 0 || endnoteChanges < 0 ? -1 : (long) footnoteChanges + endnoteChanges;
    }


}
