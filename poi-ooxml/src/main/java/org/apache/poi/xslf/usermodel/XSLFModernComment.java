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

package org.apache.poi.xslf.usermodel;

import java.awt.geom.Point2D;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTAuthor;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTComment;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTCommentList;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTCommentReply;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.STCommentStatus;
import org.apache.poi.common.usermodel.ThreadedComment;
import org.apache.poi.ooxml.util.POIXMLDateTimes;
import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.util.Units;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlDateTime;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPoint2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTRegularTextRun;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBody;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextField;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextLineBreak;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraph;

/**
 * A modern comment of a slide: a comment as PowerPoint 365 writes it, or a reply to one.
 *
 * @see XSLFSlide#getModernComments()
 * @since 6.1.0
 */
public class XSLFModernComment implements ThreadedComment {
    static final String NS_COMMAND = "http://schemas.microsoft.com/office/powerpoint/2013/main/command";

    private static final DateTimeFormatter CREATED_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS", Locale.ROOT);

    private final CTComment comment;
    private final CTCommentReply reply;
    private final XSLFModernComment parent;
    private final XMLSlideShow ppt;

    XSLFModernComment(CTComment comment, XMLSlideShow ppt) {
        this.comment = comment;
        this.reply = null;
        this.parent = null;
        this.ppt = ppt;
    }

    private XSLFModernComment(CTCommentReply reply, XSLFModernComment parent) {
        this.comment = null;
        this.reply = reply;
        this.parent = parent;
        this.ppt = parent.ppt;
    }

    /**
     * Adds a comment to a comments part: a comment on the slide as a whole, by an author who is
     * added to the authors of the presentation if not there, with the current time as its date
     *
     * @param slideId the id the presentation has for the slide
     * @param creationId the id the slide itself has, 0 if it has none
     */
    static XSLFModernComment create(XSLFModernComments part, XMLSlideShow ppt, long slideId, long creationId,
            String author, String text) {
        CTCommentList list = part.getCTCommentList();
        if (list == null) {
            throw new IllegalStateException("The comments of the slide could not be read, so none can be added");
        }
        CTAuthor ctAuthor = ppt.createAuthors().getOrCreateAuthor(author);
        CTComment ct = list.addNewCm();
        ct.setId(XSLFAuthors.newId());
        ct.setAuthorId(ctAuthor.getId());
        // what the comment is on: the slide, as PowerPoint writes it
        try (XmlCursor cursor = ct.newCursor()) {
            cursor.toEndToken();
            cursor.beginElement(new QName(NS_COMMAND, "sldMkLst", "pc"));
            cursor.insertNamespace("pc", NS_COMMAND);
            cursor.insertElement(new QName(NS_COMMAND, "docMk", "pc"));
            cursor.beginElement(new QName(NS_COMMAND, "sldMk", "pc"));
            cursor.insertAttributeWithValue("cId", Long.toString(creationId));
            cursor.insertAttributeWithValue("sldId", Long.toString(slideId));
        }
        XSLFModernComment comment = new XSLFModernComment(ct, ppt);
        comment.setCreated(Instant.now());
        comment.setText(text);
        return comment;
    }

    /**
     * @return the underlying XML bean, or {@code null} if this is a reply
     * @see #getCTCommentReply()
     */
    public CTComment getCTComment() {
        return comment;
    }

    /**
     * @return the underlying XML bean, or {@code null} if this is not a reply
     * @see #getCTComment()
     */
    public CTCommentReply getCTCommentReply() {
        return reply;
    }

    /**
     * @return the id of the comment, a GUID in braces
     */
    @Override
    public String getId() {
        return reply == null ? comment.getId() : reply.getId();
    }

    /**
     * @return the id of the author of the comment, a GUID in braces
     * @see XSLFAuthors#getAuthor(String)
     */
    public String getAuthorId() {
        return reply == null ? comment.getAuthorId() : reply.getAuthorId();
    }

    /**
     * Gets the author of the comment from the authors part of the presentation.
     *
     * @return the author, or {@code null} if the presentation does not have it
     * @see XMLSlideShow#getAuthors()
     */
    public CTAuthor getCTAuthor() {
        XSLFAuthors authors = ppt.getAuthors();
        return authors == null ? null : authors.getAuthor(getAuthorId());
    }

    /**
     * Makes another author the author of the comment.
     *
     * @param author the name of the author, who is added to the authors of the presentation
     *        if not there
     * @since 6.1.0
     */
    public void setAuthor(String author) {
        String id = ppt.createAuthors().getOrCreateAuthor(author).getId();
        if (reply == null) {
            comment.setAuthorId(id);
        } else {
            reply.setAuthorId(id);
        }
    }

    /**
     * @return the name of the author of the comment, or {@code null} if the presentation
     *         does not have it
     */
    @Override
    public String getAuthor() {
        CTAuthor author = getCTAuthor();
        return author == null ? null : author.getName();
    }

    /**
     * @return the initials of the author of the comment, or {@code null} if the presentation
     *         does not have them
     */
    public String getAuthorInitials() {
        CTAuthor author = getCTAuthor();
        return author == null || !author.isSetInitials() ? null : author.getInitials();
    }

    /**
     * @return the date and time the comment was made as the presentation has it, which is in
     *         UTC when PowerPoint wrote it, or {@code null} if it has none
     * @see #getCreated()
     */
    @Override
    public LocalDateTime getLocalDateTime() {
        return POIXMLDateTimes.toLocalDateTime(reply == null ? comment.xgetCreated() : reply.xgetCreated());
    }

    /**
     * Gets the time the comment was made. PowerPoint writes the time in UTC, without saying
     * so, which is how a time without an offset is read here.
     *
     * @return the time the comment was made, or {@code null} if it has none or one that
     *         cannot be read
     * @since 6.1.0
     */
    public Instant getCreated() {
        return POIXMLDateTimes.toInstantUtc(reply == null ? comment.xgetCreated() : reply.xgetCreated());
    }

    /**
     * Sets the time the comment was made, which is written in UTC to the millisecond, as
     * PowerPoint writes it.
     *
     * @param created the time the comment was made
     * @since 6.1.0
     */
    public void setCreated(Instant created) {
        XmlDateTime value = XmlDateTime.Factory.newInstance();
        value.setStringValue(CREATED_FORMAT.format(created.atOffset(ZoneOffset.UTC)));
        if (reply == null) {
            comment.xsetCreated(value);
        } else {
            reply.xsetCreated(value);
        }
    }

    /**
     * Gets the text of the comment. Its paragraphs and line breaks are separated by a newline.
     *
     * @return the text, empty if the comment has none
     */
    @Override
    public String getText() {
        CTTextBody body = null;
        if (reply != null) {
            body = reply.isSetTxBody() ? reply.getTxBody() : null;
        } else if (comment.isSetTxBody()) {
            body = comment.getTxBody();
        }
        if (body == null) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        boolean first = true;
        for (CTTextParagraph paragraph : body.getPArray()) {
            if (!first) {
                text.append('\n');
            }
            first = false;
            try (XmlCursor cursor = paragraph.newCursor()) {
                for (boolean more = cursor.toFirstChild(); more; more = cursor.toNextSibling()) {
                    XmlObject child = cursor.getObject();
                    if (child instanceof CTRegularTextRun run) {
                        text.append(run.getT());
                    } else if (child instanceof CTTextField field) {
                        if (field.isSetT()) {
                            text.append(field.getT());
                        }
                    } else if (child instanceof CTTextLineBreak) {
                        text.append('\n');
                    }
                }
            }
        }
        return text.toString();
    }

    /**
     * Sets the text of the comment, as plain text: what the text had of formatting, links and
     * mentions of people is lost.
     *
     * @param text the text, of which each line becomes a paragraph; {@code null} is as empty
     * @since 6.1.0
     */
    public void setText(String text) {
        CTTextBody body;
        if (reply != null) {
            body = reply.isSetTxBody() ? reply.getTxBody() : reply.addNewTxBody();
        } else {
            body = comment.isSetTxBody() ? comment.getTxBody() : comment.addNewTxBody();
        }
        if (body.getBodyPr() == null) {
            body.addNewBodyPr();
        }
        if (!body.isSetLstStyle()) {
            body.addNewLstStyle();
        }
        for (int i = body.sizeOfPArray() - 1; i >= 0; i--) {
            body.removeP(i);
        }
        for (String line : (text == null ? "" : text).split("\\r\\n|\\r|\\n", -1)) {
            CTTextParagraph paragraph = body.addNewP();
            if (!line.isEmpty()) {
                paragraph.addNewR().setT(line);
            }
        }
    }

    /**
     * Gets the status of the comment itself. PowerPoint resolves a thread by the status of the
     * comment that starts it, see {@link #isResolved()}.
     *
     * @return the status, {@code active} if the presentation does not give one
     */
    public STCommentStatus.Enum getStatus() {
        STCommentStatus.Enum status = reply == null ? comment.getStatus() : reply.getStatus();
        return status == null ? STCommentStatus.ACTIVE : status;
    }

    /**
     * Whether the thread of the comment is resolved: the comment that starts the thread has the
     * status {@code resolved}.
     *
     * @return whether the thread is resolved
     */
    @Override
    public boolean isResolved() {
        return (parent == null ? this : parent).getStatus() == STCommentStatus.RESOLVED;
    }

    /**
     * Resolves the thread of the comment, or opens it again: sets the status of the comment
     * that starts the thread.
     *
     * @param resolved whether the thread is resolved
     * @since 6.1.0
     */
    public void setResolved(boolean resolved) {
        CTComment first = parent == null ? comment : parent.comment;
        if (resolved) {
            first.setStatus(STCommentStatus.RESOLVED);
        } else if (first.isSetStatus()) {
            first.unsetStatus();
        }
    }

    /**
     * @return whether the comment is a reply to another comment
     */
    @Override
    public boolean isReply() {
        return reply != null;
    }

    /**
     * @return the comment this comment replies to, or {@code null} if it is not a reply
     */
    @Override
    public XSLFModernComment getParent() {
        return parent;
    }

    /**
     * @return the replies to the comment in the order of the presentation, not modifiable,
     *         empty if there are none or this is a reply
     */
    @Override
    public List<XSLFModernComment> getReplies() {
        if (comment == null || !comment.isSetReplyLst()) {
            return Collections.emptyList();
        }
        List<XSLFModernComment> replies = new ArrayList<>();
        for (CTCommentReply ct : comment.getReplyLst().getReplyArray()) {
            replies.add(new XSLFModernComment(ct, this));
        }
        return Collections.unmodifiableList(replies);
    }

    /**
     * Adds a reply to the thread of the comment, with the current time as its date. A reply
     * to a reply is a reply to the comment that starts the thread, as PowerPoint has no
     * replies to replies.
     *
     * @param author the name of the author of the reply, who is added to the authors of the
     *        presentation if not there
     * @param text the text of the reply
     * @return the reply
     * @since 6.1.0
     */
    public XSLFModernComment createReply(String author, String text) {
        if (parent != null) {
            return parent.createReply(author, text);
        }
        CTAuthor ctAuthor = ppt.createAuthors().getOrCreateAuthor(author);
        CTCommentReply ct = (comment.isSetReplyLst() ? comment.getReplyLst() : comment.addNewReplyLst()).addNewReply();
        ct.setId(XSLFAuthors.newId());
        ct.setAuthorId(ctAuthor.getId());
        XSLFModernComment created = new XSLFModernComment(ct, this);
        created.setCreated(Instant.now());
        created.setText(text);
        return created;
    }

    /**
     * Removes a reply from the thread of this comment.
     *
     * @param remove a reply to this comment
     * @return whether it was a reply to this comment
     * @since 6.1.0
     * @see XSLFSlide#removeModernComment(XSLFModernComment)
     */
    public boolean removeReply(XSLFModernComment remove) {
        if (comment == null || remove == null || remove.reply == null || !comment.isSetReplyLst()) {
            return false;
        }
        CTCommentReply[] replies = comment.getReplyLst().getReplyArray();
        for (int i = 0; i < replies.length; i++) {
            if (replies[i] == remove.reply) {
                comment.getReplyLst().removeReply(i);
                if (replies.length == 1) {
                    comment.unsetReplyLst();
                }
                return true;
            }
        }
        return false;
    }

    /**
     * Gets where the comment is on the slide. A reply is where the comment it replies to is.
     *
     * @return the position in points, or {@code null} if the presentation does not give one
     */
    public Point2D getOffset() {
        CTComment ct = parent == null ? comment : parent.comment;
        if (ct == null || !ct.isSetPos()) {
            return null;
        }
        CTPoint2D pos = ct.getPos();
        return new Point2D.Double(
                Units.toPoints(POIXMLUnits.parseLength(pos.xgetX())),
                Units.toPoints(POIXMLUnits.parseLength(pos.xgetY())));
    }

    /**
     * Sets where the comment is on the slide. The place of a reply is that of the comment it
     * replies to, which this sets.
     *
     * @param offset the position in points, or {@code null} for the comment to have none
     * @since 6.1.0
     */
    public void setOffset(Point2D offset) {
        CTComment ct = parent == null ? comment : parent.comment;
        if (offset == null) {
            if (ct.isSetPos()) {
                ct.unsetPos();
            }
            return;
        }
        CTPoint2D pos = ct.isSetPos() ? ct.getPos() : ct.addNewPos();
        pos.setX(Units.toEMU(offset.getX()));
        pos.setY(Units.toEMU(offset.getY()));
    }
}
