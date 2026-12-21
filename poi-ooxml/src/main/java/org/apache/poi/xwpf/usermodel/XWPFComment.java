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

import com.microsoft.schemas.office.word.x2012.wordml.CTCommentEx;
import com.microsoft.schemas.office.word.x2016.wordml.cid.CTCommentId;
import com.microsoft.schemas.office.word.x2018.wordml.cex.CTCommentExtensible;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import javax.xml.namespace.QName;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * Sketch of XWPF comment class
 */
public class XWPFComment implements IBody {
    private static final QName PARA_ID = new QName("http://schemas.microsoft.com/office/word/2010/wordml", "paraId");

    protected CTComment ctComment;
    protected XWPFComments comments;
    protected XWPFDocument document;
    private List<XWPFParagraph> paragraphs = new ArrayList<>();
    private List<XWPFTable> tables = new ArrayList<>();
    private List<IBodyElement> bodyElements = new ArrayList<>();

    public XWPFComment(CTComment ctComment, XWPFComments comments) {
        this.comments = comments;
        this.ctComment = ctComment;
        this.document = comments.getXWPFDocument();
        init();
    }

    protected void init() {
        try (XmlCursor cursor = ctComment.newCursor()) {
            cursor.selectPath("./*");
            while (cursor.toNextSelection()) {
                XmlObject o = cursor.getObject();
                if (o instanceof CTP ctp) {
                    XWPFParagraph p = new XWPFParagraph(ctp, this);
                    bodyElements.add(p);
                    paragraphs.add(p);
                } else if (o instanceof CTTbl table) {
                    XWPFTable t = new XWPFTable(table, this, false);
                    bodyElements.add(t);
                    tables.add(t);
                } else if (o instanceof CTSdtBlock block) {
                    XWPFSDT c = new XWPFSDT(block, this);
                    bodyElements.add(c);
                }

            }
        }
    }

    /**
     * Get the Part to which the comment belongs, which you need for adding
     * relationships to other parts
     *
     * @return {@link POIXMLDocumentPart} that contains the comment.
     * @see org.apache.poi.xwpf.usermodel.IBody#getPart()
     */
    @Override
    public POIXMLDocumentPart getPart() {
        return comments;
    }

    /**
     * Get the part type {@link BodyType} of the comment.
     *
     * @return The {@link BodyType} value.
     * @see org.apache.poi.xwpf.usermodel.IBody#getPartType()
     */
    @Override
    public BodyType getPartType() {
        return BodyType.COMMENT;
    }

    /**
     * Gets the body elements ({@link IBodyElement}) of the comment.
     *
     * @return List of body elements.
     */
    @Override
    public List<IBodyElement> getBodyElements() {
        return Collections.unmodifiableList(bodyElements);
    }

    /**
     * Returns the paragraph(s) that holds the text of the comment.
     */
    @Override
    public List<XWPFParagraph> getParagraphs() {
        return Collections.unmodifiableList(paragraphs);
    }

    /**
     * Get the list of {@link XWPFTable}s in the comment.
     *
     * @return List of tables
     */
    @Override
    public List<XWPFTable> getTables() {
        return Collections.unmodifiableList(tables);
    }

    @Override
    public XWPFParagraph getParagraph(CTP p) {
        for (XWPFParagraph paragraph : paragraphs) {
            if (paragraph.getCTP().equals(p))
                return paragraph;
        }
        return null;
    }

    @Override
    public XWPFTable getTable(CTTbl ctTable) {
        for (XWPFTable table : tables) {
            if (table == null)
                return null;
            if (table.getCTTbl().equals(ctTable))
                return table;
        }
        return null;
    }

    @Override
    public XWPFParagraph getParagraphArray(int pos) {
        if (pos >= 0 && pos < paragraphs.size()) {
            return paragraphs.get(pos);
        }
        return null;
    }

    @Override
    public XWPFTable getTableArray(int pos) {
        if (pos >= 0 && pos < tables.size()) {
            return tables.get(pos);
        }
        return null;
    }

    @Override
    public XWPFParagraph insertNewParagraph(XmlCursor cursor) {
        if (isCursorInCmt(cursor)) {
            String uri = CTP.type.getName().getNamespaceURI();
            String localPart = "p";
            cursor.beginElement(localPart, uri);
            cursor.toParent();
            CTP p = (CTP) cursor.getObject();
            XWPFParagraph newP = new XWPFParagraph(p, this);
            comments.paraIdsChanged();
            XmlObject o = null;
            while (!(o instanceof CTP) && (cursor.toPrevSibling())) {
                o = cursor.getObject();
            }
            if ((!(o instanceof CTP ctp)) || o == p) {
                paragraphs.add(0, newP);
            } else {
                int pos = paragraphs.indexOf(getParagraph(ctp)) + 1;
                paragraphs.add(pos, newP);
            }
            int i = 0;
            try (XmlCursor p2 = p.newCursor()) {
                cursor.toCursor(p2);
            }
            while (cursor.toPrevSibling()) {
                o = cursor.getObject();
                if (o instanceof CTP || o instanceof CTTbl)
                    i++;
            }
            bodyElements.add(i, newP);
            try (XmlCursor p2 = p.newCursor()) {
                cursor.toCursor(p2);
                cursor.toEndToken();
            }
            return newP;
        }
        return null;
    }

    private boolean isCursorInCmt(XmlCursor cursor) {
        try (XmlCursor verify = cursor.newCursor()) {
            verify.toParent();
            return (verify.getObject() == this.ctComment);
        }
    }

    @Override
    public XWPFTable insertNewTbl(XmlCursor cursor) {
        if (isCursorInCmt(cursor)) {
            String uri = CTTbl.type.getName().getNamespaceURI();
            String localPart = "tbl";
            cursor.beginElement(localPart, uri);
            cursor.toParent();
            CTTbl t = (CTTbl) cursor.getObject();
            XWPFTable newT = new XWPFTable(t, this);
            cursor.removeXmlContents();
            XmlObject o = null;
            while (!(o instanceof CTTbl) && (cursor.toPrevSibling())) {
                o = cursor.getObject();
            }
            if (!(o instanceof CTTbl tbl)) {
                tables.add(0, newT);
            } else {
                int pos = tables.indexOf(getTable(tbl)) + 1;
                tables.add(pos, newT);
            }
            int i = 0;
            try (XmlCursor cursor2 = t.newCursor()) {
                while (cursor2.toPrevSibling()) {
                    o = cursor2.getObject();
                    if (o instanceof CTP || o instanceof CTTbl) {
                        i++;
                    }
                }
            }
            bodyElements.add(i, newT);
            try (XmlCursor cursor2 = t.newCursor()) {
                cursor.toCursor(cursor2);
                cursor.toEndToken();
            }
            return newT;
        }
        return null;
    }

    @Override
    public void insertTable(int pos, XWPFTable table) {
        bodyElements.add(pos, table);
        int i = 0;
        for (CTTbl tbl : ctComment.getTblArray()) {
            if (tbl == table.getCTTbl()) {
                break;
            }
            i++;
        }
        tables.add(i, table);

    }

    @Override
    public XWPFTableCell getTableCell(CTTc cell) {
        XmlObject o;
        CTRow row;
        try (final XmlCursor cursor = cell.newCursor()) {
            cursor.toParent();
            o = cursor.getObject();
            if (!(o instanceof CTRow ctRow)) {
                return null;
            }
            row = ctRow;
        }
        CTTbl tbl = XWPFTable.getParentTable(row);
        if (tbl == null) {
            return null;
        }
        XWPFTable table = getTable(tbl);
        if (table == null) {
            return null;
        }
        XWPFTableRow tableRow = table.getRow(row);
        return tableRow.getTableCell(cell);
    }

    /**
     * Get the {@link XWPFDocument} the comment is part of.
     *
     * @see org.apache.poi.xwpf.usermodel.IBody#getXWPFDocument()
     */
    @Override
    public XWPFDocument getXWPFDocument() {
        return document;
    }

    public String getText() {
        StringBuilder text = new StringBuilder();
        for (XWPFParagraph p : paragraphs) {
            if (text.length() > 0) {
                text.append("\n");
            }
            text.append(p.getText());
        }
        return text.toString();
    }

    public XWPFParagraph createParagraph() {
        XWPFParagraph paragraph = new XWPFParagraph(ctComment.addNewP(), this);
        comments.paraIdsChanged();
        paragraphs.add(paragraph);
        bodyElements.add(paragraph);
        return paragraph;
    }

    public void removeParagraph(XWPFParagraph paragraph) {
        removeParagraph(paragraph, false);
    }

    /**
     * Removes a paragraph from this comment.
     * <p>
     * With {@code removeUnusedParts}, the pictures and hyperlink targets that only the removed
     * paragraph referred to are removed as well, in the same way as with
     * {@link XWPFDocument#removeBodyElement(int, boolean)}.
     *
     * @param paragraph the paragraph to remove
     * @param removeUnusedParts whether to remove the relations and parts only the paragraph used
     * @since 6.1.0
     */
    public void removeParagraph(XWPFParagraph paragraph, boolean removeUnusedParts) {
        if (paragraphs.contains(paragraph)) {
            CTP ctP = paragraph.getCTP();
            XWPFRemovedContent removed = XWPFRemovedContent.of(this, removeUnusedParts);
            if (removed != null) {
                removed.collect(ctP);
            }
            try (XmlCursor c = ctP.newCursor()) {
                c.removeXml();
            }
            paragraphs.remove(paragraph);
            comments.paraIdsChanged();
            bodyElements.remove(paragraph);
            if (removed != null) {
                removed.release();
            }
        }
    }

    public void removeTable(XWPFTable table) {
        removeTable(table, false);
    }

    /**
     * Removes a table from this comment.
     * <p>
     * With {@code removeUnusedParts}, the pictures and hyperlink targets that only the removed
     * table referred to are removed as well, in the same way as with
     * {@link XWPFDocument#removeBodyElement(int, boolean)}.
     *
     * @param table the table to remove
     * @param removeUnusedParts whether to remove the relations and parts only the table used
     * @since 6.1.0
     */
    public void removeTable(XWPFTable table, boolean removeUnusedParts) {
        if (tables.contains(table)) {
            CTTbl ctTbl = table.getCTTbl();
            XWPFRemovedContent removed = XWPFRemovedContent.of(this, removeUnusedParts);
            if (removed != null) {
                removed.collect(ctTbl);
            }
            try (XmlCursor c = ctTbl.newCursor()) {
                c.removeXml();
            }
            tables.remove(table);
            bodyElements.remove(table);
            if (removed != null) {
                removed.release();
            }
        }
    }

    public XWPFTable createTable(int rows, int cols) {
        XWPFTable table = new XWPFTable(ctComment.addNewTbl(), this, rows, cols);
        tables.add(table);
        bodyElements.add(table);
        return table;
    }

    /**
     * Gets the underlying CTComment object for the comment.
     *
     * @return CTComment object
     */
    public CTComment getCtComment() {
        return ctComment;
    }

    /**
     * The owning object for this comment
     *
     * @return The {@link XWPFComments} object that contains this comment.
     */
    public XWPFComments getComments() {
        return comments;
    }

    /**
     * Get a unique identifier for the current comment. The restrictions on the
     * id attribute, if any, are defined by the parent XML element. If this
     * attribute is omitted, then the document is non-conformant.
     *
     * @return string id
     */
    public String getId() {
        final BigInteger id = ctComment.getId();
        return id == null ? "-1" : id.toString();
    }

    /**
     * Get the author of the current comment
     *
     * @return author of the current comment
     */
    public String getAuthor() {
        return ctComment.getAuthor();
    }

    /**
     * Specifies the author for the current comment If this attribute is
     * omitted, then no author shall be associated with the parent annotation
     * type.
     *
     * @param author author of the current comment
     */
    public void setAuthor(String author) {
        ctComment.setAuthor(author);
    }

    /**
     * Get the initials of the author of the current comment
     *
     * @return initials the initials of the author of the current comment
     */
    public String getInitials() {
        return ctComment.getInitials();
    }

    /**
     * Specifies the initials of the author of the current comment
     *
     * @param initials the initials of the author of the current comment
     */
    public void setInitials(String initials) {
        ctComment.setInitials(initials);
    }

    /**
     * Get the date information of the current comment
     *
     * @return the date information for the current comment.
     */
    public Calendar getDate() {
        return ctComment.getDate();
    }

    /**
     * Specifies the date information for the current comment. If this attribute
     * is omitted, then no date information shall be associated with the parent
     * annotation type.
     *
     * @param date the date information for the current comment.
     */
    public void setDate(Calendar date) {
        ctComment.setDate(date);
    }

    /**
     * Gets the id of the last paragraph of the comment ({@code w14:paraId}). The other comment
     * parts of a document refer to a comment by this id, see {@link XWPFCommentsExtended} and
     * {@link XWPFCommentsIds}.
     *
     * @return the paragraph id as it is in the document, a hexadecimal number, or {@code null}
     *         if the comment has no paragraph or its last paragraph has no id
     * @since 6.1.0
     */
    public String getParaId() {
        int size = ctComment.sizeOfPArray();
        if (size == 0) {
            return null;
        }
        try (XmlCursor cursor = ctComment.getPArray(size - 1).newCursor()) {
            return cursor.getAttributeText(PARA_ID);
        }
    }

    /**
     * Gets the comment this comment is a reply to, as the comments extended part of the
     * document has it ({@code w15:paraIdParent}).
     *
     * @return the comment replied to, or {@code null} if this comment is not a reply, or the
     *         document does not say so
     * @see XWPFDocument#getDocCommentsExtended()
     * @since 6.1.0
     */
    public XWPFComment getParentComment() {
        CTCommentEx commentEx = getCommentEx();
        if (commentEx == null) {
            return null;
        }
        XWPFComment parent = comments.getCommentByParaId(XWPFCommentsExtended.key(commentEx.xgetParaIdParent()));
        return parent == this ? null : parent;
    }

    /**
     * Gets the comments that are replies to this comment, in the order of the comments part.
     *
     * @return the replies, empty if there are none
     * @see #getParentComment()
     * @since 6.1.0
     */
    public List<XWPFComment> getReplies() {
        String paraId = getParaId();
        XWPFCommentsExtended extended = document == null ? null : document.getDocCommentsExtended();
        if (paraId == null || extended == null || comments.getCommentByParaId(paraId) != this) {
            return Collections.emptyList();
        }
        List<XWPFComment> replies = new ArrayList<>();
        for (XWPFComment comment : comments.getComments()) {
            CTCommentEx commentEx = comment == this ? null : extended.getCommentEx(comment.getParaId());
            if (commentEx != null && paraId.equalsIgnoreCase(XWPFCommentsExtended.key(commentEx.xgetParaIdParent()))) {
                replies.add(comment);
            }
        }
        return Collections.unmodifiableList(replies);
    }

    /**
     * Whether the comment is marked as resolved, as the comments extended part of the document
     * has it ({@code w15:done}). Word marks the first comment of a thread and its replies alike.
     *
     * @return {@code true} if the comment is resolved, {@code false} if it is not, or the
     *         document does not say so
     * @see XWPFDocument#getDocCommentsExtended()
     * @since 6.1.0
     */
    public boolean isResolved() {
        CTCommentEx commentEx = getCommentEx();
        return commentEx != null && POIXMLUnits.parseOnOff(commentEx.xgetDone());
    }

    /**
     * Gets the durable id of the comment, as the comments ids part of the document has it
     * ({@code w16cid:durableId}). Unlike {@link #getId()}, it stays the same when the document
     * is edited.
     *
     * @return the durable id as it is in the document, a hexadecimal number, or {@code null}
     *         if the document has none for this comment
     * @see XWPFDocument#getDocCommentsIds()
     * @since 6.1.0
     */
    public String getDurableId() {
        XWPFCommentsIds ids = document == null ? null : document.getDocCommentsIds();
        CTCommentId commentId = ids == null ? null : ids.getCommentId(getParaId());
        return commentId == null || commentId.xgetDurableId() == null
                ? null : commentId.xgetDurableId().getStringValue();
    }

    /**
     * Gets the time the comment was made in UTC, as the comments extensible part of the document
     * has it ({@code w16cex:dateUtc}). The value of {@link #getDate()} is the local time of the
     * author, in a time zone the document does not tell.
     *
     * @return the UTC time, or {@code null} if the document has none for this comment
     * @see XWPFDocument#getDocCommentsExtensible()
     * @since 6.1.0
     */
    public Calendar getDateUtc() {
        XWPFCommentsExtensible extensible = document == null ? null : document.getDocCommentsExtensible();
        CTCommentExtensible entry = extensible == null ? null : extensible.getCommentExtensible(getDurableId());
        return entry == null ? null : entry.getDateUtc();
    }

    private CTCommentEx getCommentEx() {
        XWPFCommentsExtended extended = document == null ? null : document.getDocCommentsExtended();
        return extended == null ? null : extended.getCommentEx(getParaId());
    }

}
