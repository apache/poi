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
import com.microsoft.schemas.office.word.x2026.wordml.cei.CTCommentEntityInfo;
import org.apache.poi.common.usermodel.ThreadedComment;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.ooxml.util.POIXMLDateTimes;
import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.util.LocaleUtil;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import javax.xml.namespace.QName;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * Sketch of XWPF comment class
 */
public class XWPFComment implements IBody, ThreadedComment {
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
            String paraId = getParaId();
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
            keepParaId(paraId);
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

    @Override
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
        String paraId = getParaId();
        XWPFParagraph paragraph = new XWPFParagraph(ctComment.addNewP(), this);
        comments.paraIdsChanged();
        paragraphs.add(paragraph);
        bodyElements.add(paragraph);
        keepParaId(paraId);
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
            String paraId = getParaId();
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
            keepParaId(paraId);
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
    @Override
    public String getId() {
        final BigInteger id = ctComment.getId();
        return id == null ? "-1" : id.toString();
    }

    /**
     * Get the author of the current comment
     *
     * @return author of the current comment
     */
    @Override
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
     * @see #getLocalDateTime()
     */
    public Calendar getDate() {
        return ctComment.getDate();
    }

    /**
     * @return the date and time of the comment as the document has it, which is the local
     *         time of the author when Word wrote it, or {@code null} if it has none
     * @see #getDateUtc()
     * @since 6.1.0
     */
    @Override
    public LocalDateTime getLocalDateTime() {
        return POIXMLDateTimes.toLocalDateTime(ctComment.xgetDate());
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
     * <p>
     * The id stays with the comment when {@link #createParagraph()},
     * {@link #insertNewParagraph(XmlCursor)} or {@link #removeParagraph(XWPFParagraph)} change
     * which paragraph is the last: it is moved to that paragraph, so that the other parts still
     * find the comment.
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
     * The same as {@link #getParentComment()}.
     *
     * @return the comment replied to, or {@code null} if this comment is not a reply, or the
     *         document does not say so
     * @since 6.1.0
     */
    @Override
    public XWPFComment getParent() {
        return getParentComment();
    }

    /**
     * @return whether the comment is a reply to another comment of the document
     * @see #getParentComment()
     * @since 6.1.0
     */
    @Override
    public boolean isReply() {
        return getParentComment() != null;
    }

    /**
     * Gets the comments that are replies to this comment, in the order of the comments part.
     *
     * @return the replies, empty if there are none
     * @see #getParentComment()
     * @since 6.1.0
     */
    @Override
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
    @Override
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
     * has it ({@code w16cex:dateUtc}) or, if that part has none, as the comment itself has it
     * ({@code w16du:dateUtc}). The value of {@link #getDate()} is the local time of the
     * author, in a time zone the document does not tell.
     *
     * @return the UTC time, or {@code null} if the document has none for this comment
     * @see XWPFDocument#getDocCommentsExtensible()
     * @since 6.1.0
     */
    public Instant getDateUtc() {
        CTCommentExtensible entry = getCommentExtensible();
        Instant date = entry == null || !entry.isSetDateUtc()
                ? null : XWPFWordExtensions.parseUtc(entry.xgetDateUtc().getStringValue());
        return date != null ? date : XWPFWordExtensions.getDateUtc(ctComment);
    }

    /**
     * Gets what the comments extensible part of the document has about the entity this comment
     * is of ({@code cei:commentEntityInfo}), which Word has written since 2026.
     *
     * @return the comment entity info, or {@code null} if the document has none for this comment
     * @see #getEntityType()
     * @since 6.1.0
     */
    public CTCommentEntityInfo getCommentEntityInfo() {
        CTCommentExtensible entry = getCommentExtensible();
        return entry == null || !entry.isSetExtLst()
                ? null : XWPFWordExtensions.getCommentEntityInfo(entry.getExtLst());
    }

    /**
     * Gets the type of the comment ({@code cei:entityType}). [MS-DOCX] says no more of it than
     * that it is a number, 0 if a comment entity info does not give one.
     *
     * @return the type, or {@code null} if the document has no comment entity info for this comment
     * @see #getCommentEntityInfo()
     * @since 6.1.0
     */
    public Long getEntityType() {
        CTCommentEntityInfo info = getCommentEntityInfo();
        return info == null ? null : Long.valueOf(info.getEntityType());
    }

    private CTCommentExtensible getCommentExtensible() {
        XWPFCommentsExtensible extensible = document == null ? null : document.getDocCommentsExtensible();
        return extensible == null ? null : extensible.getCommentExtensible(getDurableId());
    }

    /**
     * Adds a reply to this comment, as Word does: a comment that the comments extended part of
     * the document, which is created if needed, says to be a reply to this one. If this comment
     * is a reply itself, the new comment replies to the same comment, as Word has one level of
     * replies. The reply is resolved if that comment is.
     * <p>
     * The reply has one empty paragraph to write its text to, see {@link #getParagraphArray(int)}.
     * As for any comment, Word shows the reply only if the document refers to it; Word puts the
     * range and the reference of a reply where those of the comment replied to are.
     *
     * @param cid the comment id of the reply, which no other comment of the document has
     * @return the reply
     * @throws IllegalStateException if the comments extended part of the document could not be parsed
     * @see #getReplies()
     * @since 6.1.0
     */
    public XWPFComment createReply(BigInteger cid) {
        XWPFComment first = getFirstOfThread();
        CTCommentEx parentEx = first.getOrAddCommentEx();
        XWPFComment reply = comments.createComment(cid);
        CTCommentEx replyEx = reply.getOrAddCommentEx();
        replyEx.xsetParaIdParent(XWPFCommentsExtended.hex(first.getParaId()));
        replyEx.setDone(POIXMLUnits.parseOnOff(parentEx.xgetDone()));
        return reply;
    }

    /**
     * Marks the comment as resolved or as open, as Word does: in the comments extended part of
     * the document, which is created if needed, for the comment that starts the thread and all
     * the replies to it.
     * <p>
     * A comment is known to that part by the id of its last paragraph. A comment that has no
     * such id gets one, and an empty paragraph first if it has no paragraph.
     *
     * @param resolved whether the thread of this comment is resolved
     * @throws IllegalStateException if the comments extended part of the document could not be parsed
     * @see #isResolved()
     * @since 6.1.0
     */
    public void setResolved(boolean resolved) {
        XWPFComment first = getFirstOfThread();
        first.getOrAddCommentEx().setDone(resolved);
        for (XWPFComment reply : first.getReplies()) {
            reply.getOrAddCommentEx().setDone(resolved);
        }
    }

    /**
     * Sets the time the comment was made in UTC, in the comments extensible part of the document.
     * That part knows a comment by its durable id, so the comment gets one in the comments ids
     * part if it has none. Both parts are created if needed.
     *
     * @param date the time the comment was made, or {@code null} for none
     * @throws IllegalStateException if one of the two parts could not be parsed
     * @see #getDateUtc()
     * @see #getDurableId()
     * @since 6.1.0
     */
    public void setDateUtc(Instant date) {
        if (date == null) {
            XWPFCommentsExtensible present = document.getDocCommentsExtensible();
            CTCommentExtensible entry = present == null ? null : present.getCommentExtensible(getDurableId());
            if (entry != null && entry.isSetDateUtc()) {
                entry.unsetDateUtc();
            }
            return;
        }
        XWPFCommentsExtensible extensible = document.createCommentsExtensible();
        XWPFCommentsIds ids = document.createCommentsIds();
        String paraId = ensureParaId();
        String durableId = getDurableId();
        if (durableId == null) {
            do {
                durableId = XWPFComments.newId();
            } while (extensible.getCommentExtensible(durableId) != null);
            CTCommentId commentId = ids.getCommentId(paraId);
            if (commentId == null) {
                ids.addCommentId(paraId, durableId);
            } else {
                commentId.xsetDurableId(XWPFCommentsExtended.hex(durableId));
            }
        }
        CTCommentExtensible entry = extensible.getCommentExtensible(durableId);
        if (entry == null) {
            entry = extensible.addCommentExtensible(durableId);
        }
        Calendar utc = LocaleUtil.getLocaleCalendar(LocaleUtil.TIMEZONE_UTC);
        utc.setTimeInMillis(date.toEpochMilli());
        if (utc.get(Calendar.MILLISECOND) == 0) {
            // written without a fraction of a second, as Word writes it
            utc.clear(Calendar.MILLISECOND);
        }
        entry.setDateUtc(utc);
    }

    /**
     * @return the comment that starts the thread this comment is in
     */
    private XWPFComment getFirstOfThread() {
        XWPFComment first = this;
        // Word has one level of replies, more are followed as far as it is reasonable
        for (int i = 0; i < 10; i++) {
            XWPFComment parent = first.getParentComment();
            if (parent == null || parent == this) {
                break;
            }
            first = parent;
        }
        return first;
    }

    /**
     * @return the entry of the comment in the comments extended part, which is added if needed
     */
    private CTCommentEx getOrAddCommentEx() {
        XWPFCommentsExtended extended = document.createCommentsExtended();
        String paraId = ensureParaId();
        CTCommentEx commentEx = extended.getCommentEx(paraId);
        if (commentEx == null) {
            commentEx = extended.addCommentEx(paraId);
            commentEx.setDone(false);
        }
        return commentEx;
    }

    /**
     * Gives the last paragraph of the comment an id if it has none, and the comment an empty
     * paragraph first if it has no paragraph
     *
     * @return the paragraph id
     */
    private String ensureParaId() {
        String paraId = getParaId();
        if (paraId == null) {
            if (ctComment.sizeOfPArray() == 0) {
                createParagraph();
            }
            paraId = comments.newParaId();
            setParaId(ctComment.getPArray(ctComment.sizeOfPArray() - 1), paraId);
        }
        return paraId;
    }

    /**
     * Keeps the id the other comment parts know the comment by on its last paragraph, after
     * paragraphs were added or removed
     *
     * @param paraId the id of the last paragraph before the change, or {@code null}
     */
    private void keepParaId(String paraId) {
        if (paraId == null || paraId.equals(getParaId())) {
            return;
        }
        CTP[] array = ctComment.getPArray();
        for (CTP ctp : array) {
            try (XmlCursor cursor = ctp.newCursor()) {
                if (paraId.equals(cursor.getAttributeText(PARA_ID))) {
                    cursor.removeAttribute(PARA_ID);
                }
            }
        }
        if (array.length > 0) {
            setParaId(array[array.length - 1], paraId);
        }
    }

    private void setParaId(CTP ctp, String paraId) {
        try (XmlCursor cursor = ctp.newCursor()) {
            cursor.setAttributeText(PARA_ID, paraId);
        }
        comments.paraIdsChanged();
    }

    private CTCommentEx getCommentEx() {
        XWPFCommentsExtended extended = document == null ? null : document.getDocCommentsExtended();
        return extended == null ? null : extended.getCommentEx(getParaId());
    }

}
