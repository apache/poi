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

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import javax.xml.namespace.QName;

import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.util.Internal;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTEndnotes;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFtnEdn;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.EndnotesDocument;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STFtnEdn;


/**
 * Looks after the collection of end notes for a document.
 * Managed end notes ({@link XWPFEndnote}).
 * @since 4.0.0
 */
public class XWPFEndnotes extends XWPFAbstractFootnotesEndnotes {

    protected CTEndnotes ctEndnotes;

    public XWPFEndnotes() {
        super();
    }

    /**
     * Construct XWPFEndnotes from a package part
     *
     * @param part the package part holding the data of the footnotes,
     *
     * @since 3.14-Beta1
     */
    public XWPFEndnotes(PackagePart part) {
        super(part);
    }

    /**
     * Set the end notes for this part.
     *
     * @param endnotes The endnotes to be added.
     */
    @Internal
    public void setEndnotes(CTEndnotes endnotes) {
        ctEndnotes = endnotes;
    }

    /**
     * Create a new end note and add it to the document.
     *
     * @return New XWPFEndnote
     * @since 4.0.0
     */
    public XWPFEndnote createEndnote() {
        CTFtnEdn newNote = CTFtnEdn.Factory.newInstance();
        newNote.setType(STFtnEdn.NORMAL);

        XWPFEndnote footnote = addEndnote(newNote);
        footnote.getCTFtnEdn().setId(getIdManager().nextId());
        return footnote;

    }

    /**
     * Remove the specified endnote if present.
     *
     * @return True if the endnote was removed.
     * @since 4.0.0
     * @see #removeEndnote(int)
     */
    public boolean removeFootnote(int pos) {
        return removeEndnote(pos);
    }

    /**
     * Read document
     */
    @Override
    protected void onDocumentRead() throws IOException {
        EndnotesDocument notesDoc;
        try (InputStream is = getPackagePart().getInputStream()) {
            notesDoc = EndnotesDocument.Factory.parse(is, DEFAULT_XML_OPTIONS);
            ctEndnotes = notesDoc.getEndnotes();
        } catch (XmlException e) {
            throw new POIXMLException();
        }
        XWPFDocument.checkNodeDepth(ctEndnotes);

        for (CTFtnEdn note : ctEndnotes.getEndnoteArray()) {
            listFootnote.add(new XWPFEndnote(note, this));
        }
    }

    @Override
    protected void commit() throws IOException {
        // cannot save anything if class is not initialized fully
        if (ctEndnotes == null) {
            return;
        }

        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(CTEndnotes.type.getName().getNamespaceURI(), "endnotes"));
        PackagePart part = getPackagePart();
        try (OutputStream out = part.getOutputStream()) {
            ctEndnotes.save(out, xmlOptions);
        }
    }

    /**
     * add an {@link XWPFEndnote} to the document
     */
    public void addEndnote(XWPFEndnote endnote) {
        listFootnote.add(endnote);
        ctEndnotes.addNewEndnote().set(endnote.getCTFtnEdn());
    }

    /**
     * Add an endnote to the document
     *
     * @param note Note to add
     * @return New {@link XWPFEndnote}
     */
    @Internal
    public XWPFEndnote addEndnote(CTFtnEdn note) {
        CTFtnEdn newNote = ctEndnotes.addNewEndnote();
        newNote.set(note);
        XWPFEndnote xNote = new XWPFEndnote(newNote, this);
        listFootnote.add(xNote);
        return xNote;
    }

    /**
     * Get the end note with the specified ID, if any.
     * @param id End note ID.
     * @return The end note or null if not found.
     */
    @Override
    public XWPFEndnote getFootnoteById(int id) {
        return (XWPFEndnote)super.getFootnoteById(id);
    }

    /**
     * Get the list of {@link XWPFEndnote} in the Endnotes part.
     *
     * @return List, possibly empty, of end notes.
     */
    public List<XWPFEndnote> getEndnotesList() {
        List<XWPFEndnote> resultList = new ArrayList<>();
        for (XWPFAbstractFootnoteEndnote note : listFootnote) {
            resultList.add((XWPFEndnote)note);
        }
        return resultList;
    }

    /**
     * Remove the specified end note if present.
     *
     * @param pos Array position of the endnote to be removed
     * @return True if the end note was removed.
     * @since 4.0.0
     * @see #removeEndnote(int, boolean)
     */
    public boolean removeEndnote(int pos) {
        return removeEndnote(pos, false);
    }

    /**
     * Removes the specified end note if present.
     * <p>
     * With {@code removeUnusedParts}, the pictures and hyperlink targets that only the removed
     * endnote referred to are removed as well, in the same way as with
     * {@link XWPFDocument#removeBodyElement(int, boolean)}. The references to the endnote in the
     * document are left alone.
     *
     * @param pos Array position of the endnote to be removed
     * @param removeUnusedParts whether to remove the relations and parts only the endnote used
     * @return True if the end note was removed.
     * @since 6.1.0
     */
    public boolean removeEndnote(int pos, boolean removeUnusedParts) {
        if (pos >= 0 && pos < ctEndnotes.sizeOfEndnoteArray()) {
            XWPFRemovedContent removed = XWPFRemovedContent.of(listFootnote.get(pos), removeUnusedParts);
            if (removed != null) {
                removed.collect(ctEndnotes.getEndnoteArray(pos));
            }
            ctEndnotes.removeEndnote(pos);
            listFootnote.remove(pos);
            if (removed != null) {
                removed.release();
            }
            return true;
        } else {
            return false;
        }
    }

    /**
     * Removes the relations removed content used and nothing left in the endnotes does, with their parts
     *
     * @see XWPFRemovedContent#release()
     */
    void removeUnusedRelations(XWPFRemovedContent removed) {
        removed.removeUnusedRelations(ctEndnotes, this::removeRelationAndUnusedPart);
    }



}
