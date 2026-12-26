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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;

/**
 * Base class for the Footnotes and Endnotes part implementations.
 * @since 4.0.0
 */
public abstract class XWPFAbstractFootnotesEndnotes extends POIXMLDocumentPart {

    protected XWPFDocument document;
    protected List<XWPFAbstractFootnoteEndnote> listFootnote = new NoteList();
    /** the first note of {@link #listFootnote} for each id, {@code null} until a note is looked up */
    private Map<Integer, XWPFAbstractFootnoteEndnote> notesById;
    /** the change count of {@link #listFootnote} that {@link #notesById} was built for */
    private int indexedChangeCount;
    private FootnoteEndnoteIdManager idManager;
    
    public XWPFAbstractFootnotesEndnotes(OPCPackage pkg) {
        super(pkg);
    }

    public XWPFAbstractFootnotesEndnotes(OPCPackage pkg,
            String coreDocumentRel) {
        super(pkg, coreDocumentRel);
    }

    public XWPFAbstractFootnotesEndnotes() {
        super();
    }

    public XWPFAbstractFootnotesEndnotes(PackagePart part) {
        super(part);
    }

    public XWPFAbstractFootnotesEndnotes(POIXMLDocumentPart parent, PackagePart part) {
        super(parent, part);
    }


    /**
     * @param id the id of a note, as the {@code int} value of the id in the file
     * @return the first note with the id, {@code null} if there is none
     */
    public XWPFAbstractFootnoteEndnote getFootnoteById(int id) {
        if (!(listFootnote instanceof NoteList list)) {
            // a subclass has set a list of its own
            return findFootnoteById(id);
        }
        // Each reference to a note in the document looks the note up, so the notes are indexed
        // rather than searched each time.
        if (notesById == null || indexedChangeCount != list.changeCount()) {
            indexNotes(list);
        }
        XWPFAbstractFootnoteEndnote note = notesById.get(id);
        if (note != null && hasId(note, id)) {
            return note;
        }
        // No note has the id, or the id of a note was set after the notes were indexed, which the
        // list doesn't show.
        note = findFootnoteById(id);
        if (note != null) {
            indexNotes(list);
        }
        return note;
    }

    /**
     * @return a number that goes up by one with each note that is added to or removed from the
     *      list of notes, -1 if a subclass has set a list of its own
     */
    int changeCount() {
        return listFootnote instanceof NoteList list ? list.changeCount() : -1;
    }

    private void indexNotes(NoteList list) {
        Map<Integer, XWPFAbstractFootnoteEndnote> byId = new HashMap<>();
        for (XWPFAbstractFootnoteEndnote note : list) {
            BigInteger id = note.getCTFtnEdn().getId();
            if (id != null) {
                byId.putIfAbsent(id.intValue(), note);
            }
        }
        notesById = byId;
        indexedChangeCount = list.changeCount();
    }

    private XWPFAbstractFootnoteEndnote findFootnoteById(int id) {
        for (XWPFAbstractFootnoteEndnote note : listFootnote) {
            if (hasId(note, id)) {
                return note;
            }
        }
        return null;
    }

    private static boolean hasId(XWPFAbstractFootnoteEndnote note, int id) {
        BigInteger noteId = note.getCTFtnEdn().getId();
        return noteId != null && noteId.intValue() == id;
    }

    /** A list that tells whether notes were added or removed since the notes were indexed */
    private static final class NoteList extends ArrayList<XWPFAbstractFootnoteEndnote> {
        int changeCount() {
            return modCount;
        }
    }

    /**
     * @see org.apache.poi.xwpf.usermodel.IBody#getPart()
     */
    public XWPFDocument getXWPFDocument() {
        if (document != null) {
            return document;
        } else {
            return (XWPFDocument) getParent();
        }
    }

    public void setXWPFDocument(XWPFDocument doc) {
        document = doc;
    }

    public void setIdManager(FootnoteEndnoteIdManager footnoteIdManager) {
       this.idManager = footnoteIdManager;
        
    }
    
    public FootnoteEndnoteIdManager getIdManager() {
        return this.idManager;
    }

}