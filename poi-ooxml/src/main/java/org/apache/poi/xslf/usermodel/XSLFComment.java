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
import java.util.Date;
import java.util.List;

import com.microsoft.schemas.office.powerpoint.x2012.main.CTCommentThreading;
import com.microsoft.schemas.office.powerpoint.x2012.main.CTParentCommentIdentifier;
import org.apache.poi.ooxml.util.POIXMLExtensionLists;
import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.sl.usermodel.Comment;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.util.Units;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPoint2D;
import org.openxmlformats.schemas.presentationml.x2006.main.CTComment;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommentAuthor;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommentAuthorList;

/**
 * XSLF Comment
 *
 * @since 4.0.0
 */
public class XSLFComment implements Comment {

    final CTComment comment;
    final XSLFCommentAuthors authors;
    private final XSLFComments comments;

    XSLFComment(final CTComment comment, final XSLFCommentAuthors authors) {
        this(comment, authors, null);
    }

    XSLFComment(final CTComment comment, final XSLFCommentAuthors authors, final XSLFComments comments) {
        this.comment = comment;
        this.authors = authors;
        this.comments = comments;
    }

    /**
     * @return the underlying XML bean
     * @since 6.1.0
     */
    public CTComment getCTComment() {
        return comment;
    }

    /**
     * Gets the index of the comment, which with the id of its author identifies it in the
     * presentation ({@code idx}).
     *
     * @return the index of the comment
     * @since 6.1.0
     */
    public long getIndex() {
        return comment.getIdx();
    }

    /**
     * Whether the comment is a reply to another comment, as PowerPoint 2013 and later write
     * it ({@code p15:threadingInfo}).
     *
     * @return whether the comment is a reply
     * @see #getParent()
     * @since 6.1.0
     */
    public boolean isReply() {
        return getParentCm() != null;
    }

    /**
     * Gets the comment this comment is a reply to. The names of the methods for replies are
     * those of {@link org.apache.poi.common.usermodel.ThreadedComment}, which this class does
     * not implement as its {@link #getDate()} is of another type.
     *
     * @return the comment replied to, or {@code null} if this comment is not a reply or the
     *         slide does not have the comment replied to
     * @see XSLFSlide#getComments()
     * @since 6.1.0
     */
    public XSLFComment getParent() {
        CTParentCommentIdentifier parentCm = getParentCm();
        if (parentCm == null || comments == null) {
            return null;
        }
        for (CTComment other : comments.getCTCommentsList().getCmArray()) {
            if (other != comment && other.getAuthorId() == parentCm.getAuthorId()
                    && other.getIdx() == parentCm.getIdx()) {
                return new XSLFComment(other, authors, comments);
            }
        }
        return null;
    }

    /**
     * Gets the comments of the slide that are replies to this comment.
     *
     * @return the replies in the order of the slide, not modifiable, empty if there are none
     * @see #getParent()
     * @since 6.1.0
     */
    public List<XSLFComment> getReplies() {
        if (comments == null) {
            return Collections.emptyList();
        }
        List<XSLFComment> replies = new ArrayList<>();
        for (CTComment other : comments.getCTCommentsList().getCmArray()) {
            CTParentCommentIdentifier parentCm = other == comment ? null : getParentCm(other);
            if (parentCm != null && parentCm.getAuthorId() == comment.getAuthorId()
                    && parentCm.getIdx() == comment.getIdx()) {
                replies.add(new XSLFComment(other, authors, comments));
            }
        }
        return Collections.unmodifiableList(replies);
    }

    /**
     * Gets the difference between UTC and the local time the date of the comment is in, as
     * PowerPoint 2013 and later write it ({@code p15:threadingInfo/@timeZoneBias}).
     *
     * @return the minutes to add to {@link #getDate()} to get the UTC time, or {@code null} if
     *         the comment does not say
     * @since 6.1.0
     */
    public Integer getTimeZoneBias() {
        CTCommentThreading threading = getThreading(comment);
        return threading != null && threading.isSetTimeZoneBias() ? threading.getTimeZoneBias() : null;
    }

    private CTParentCommentIdentifier getParentCm() {
        return getParentCm(comment);
    }

    private static CTParentCommentIdentifier getParentCm(CTComment comment) {
        CTCommentThreading threading = getThreading(comment);
        return threading != null && threading.isSetParentCm() ? threading.getParentCm() : null;
    }

    private static CTCommentThreading getThreading(CTComment comment) {
        return comment.isSetExtLst()
                ? POIXMLExtensionLists.find(comment.getExtLst(), CTCommentThreading.class) : null;
    }

    @Override
    public String getAuthor() {
        return authors.getAuthorById(comment.getAuthorId()).getName();
    }

    @Override
    public void setAuthor(final String author) {
        if (author == null) {
            throw new IllegalArgumentException("author must not be null");
        }
        final CTCommentAuthorList list = authors.getCTCommentAuthorsList();
        long maxId = -1;
        for (final CTCommentAuthor aut : list.getCmAuthorArray()) {
            maxId = Math.max(aut.getId(), maxId);
            if (author.equals(aut.getName())) {
                comment.setAuthorId(aut.getId());
                return;
            }
        }
        // author not found -> add new author
        final CTCommentAuthor newAuthor = list.addNewCmAuthor();
        newAuthor.setName(author);
        newAuthor.setId(maxId+1);
        // (?<!\s) only lets a match start at the beginning of a whitespace run, which is where the
        // leftmost match starts anyway - it avoids quadratic backtracking on long runs of whitespace
        newAuthor.setInitials(author.replaceAll("(?<!\\s)\\s*(\\w)\\S*", "$1").toUpperCase(LocaleUtil.getUserLocale()));
        comment.setAuthorId(maxId+1);
    }

    @Override
    public String getAuthorInitials() {
        final CTCommentAuthor aut = authors.getAuthorById(comment.getAuthorId());
        return aut == null ? null : aut.getInitials();
    }

    @Override
    public void setAuthorInitials(final String initials) {
        final CTCommentAuthor aut = authors.getAuthorById(comment.getAuthorId());
        if (aut != null) {
            aut.setInitials(initials);
        }
    }

    @Override
    public String getText() {
        return comment.getText();
    }

    @Override
    public void setText(final String text) {
        comment.setText(text);
    }

    @Override
    public Date getDate() {
        final Calendar cal = comment.getDt();
        return (cal == null) ? null : cal.getTime();
    }

    @Override
    public void setDate(final Date date) {
        final Calendar cal = LocaleUtil.getLocaleCalendar();
        cal.setTime(date);
        comment.setDt(cal);
    }

    @Override
    public Point2D getOffset() {
        final CTPoint2D pos = comment.getPos();
        return new Point2D.Double(
            Units.toPoints(POIXMLUnits.parseLength(pos.xgetX())),
            Units.toPoints(POIXMLUnits.parseLength(pos.xgetY())));
    }

    @Override
    public void setOffset(final Point2D offset) {
        CTPoint2D pos = comment.getPos();
        if (pos == null) {
            pos = comment.addNewPos();
        }
        pos.setX(Units.toEMU(offset.getX()));
        pos.setY(Units.toEMU(offset.getY()));
    }
}
