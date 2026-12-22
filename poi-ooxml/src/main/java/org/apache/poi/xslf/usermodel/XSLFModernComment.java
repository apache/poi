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
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTAuthor;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTComment;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTCommentReply;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.STCommentStatus;
import org.apache.poi.common.usermodel.ThreadedComment;
import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.util.Units;
import org.apache.xmlbeans.XmlCursor;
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
    private final CTComment comment;
    private final CTCommentReply reply;
    private final XSLFModernComment parent;
    private final XSLFAuthors authors;

    XSLFModernComment(CTComment comment, XSLFAuthors authors) {
        this.comment = comment;
        this.reply = null;
        this.parent = null;
        this.authors = authors;
    }

    private XSLFModernComment(CTCommentReply reply, XSLFModernComment parent) {
        this.comment = null;
        this.reply = reply;
        this.parent = parent;
        this.authors = parent.authors;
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
        return authors == null ? null : authors.getAuthor(getAuthorId());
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
     * @return the time the comment was made, or {@code null} if it has none
     */
    @Override
    public Calendar getDate() {
        return reply == null ? comment.getCreated() : reply.getCreated();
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
}
