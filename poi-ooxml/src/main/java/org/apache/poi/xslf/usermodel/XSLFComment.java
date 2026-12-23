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

import org.apache.xmlbeans.XmlDateTime;
import javax.xml.namespace.QName;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import com.microsoft.schemas.office.powerpoint.x2012.main.CTCommentThreading;
import com.microsoft.schemas.office.powerpoint.x2012.main.CTParentCommentIdentifier;
import org.apache.poi.common.usermodel.ThreadedComment;
import org.apache.poi.ooxml.util.POIXMLDateTimes;
import org.apache.poi.ooxml.util.POIXMLExtensionLists;
import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.sl.usermodel.Comment;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.util.Units;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPoint2D;
import org.openxmlformats.schemas.presentationml.x2006.main.CTComment;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommentAuthor;

/**
 * XSLF Comment
 *
 * @since 4.0.0
 */
public class XSLFComment implements Comment {

    private static final String THREADING_URI = "{C676402C-5697-4E1C-873F-D02D1690AC5C}";
    private static final QName THREADING_INFO =
            new QName("http://schemas.microsoft.com/office/powerpoint/2012/main", "threadingInfo", "p15");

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
     * those of {@link ThreadedComment}, which this class does not implement: see
     * {@link #asThreadedComment()}.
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

    /**
     * Adds a reply to this comment, as PowerPoint 2013 and later write it
     * ({@code p15:threadingInfo}). A reply to a reply is added to the comment that started
     * the thread, as PowerPoint does not nest replies.
     *
     * @param author the name of the author of the reply, who is added to the authors of the
     *        presentation if not there
     * @param text the text of the reply
     * @return the reply
     * @throws IllegalStateException if this comment was not read from the comments of a slide
     * @see XSLFSlide#createComment(String, String)
     * @since 6.1.0
     */
    public XSLFComment createReply(String author, String text) {
        if (comments == null) {
            throw new IllegalStateException("the comment is not in the comments part of a slide");
        }
        XSLFComment first = getParent() == null ? this : getParent();
        XSLFComment reply = create(comments, authors, author, text);
        CTParentCommentIdentifier parentCm = getThreading(reply.comment).addNewParentCm();
        parentCm.setAuthorId(first.comment.getAuthorId());
        parentCm.setIdx(first.comment.getIdx());
        reply.comment.setPos((CTPoint2D) first.comment.getPos().copy());
        return reply;
    }

    /**
     * Gets this comment as a {@link ThreadedComment}, for code that lists or extracts the
     * comment threads of documents of any kind. The view reads from this comment, so it shows
     * later changes to it.
     * <p>
     * The id of the view is the id of the author and the index of the comment, as in
     * {@code 0:3}, which is what identifies a comment of this kind in a presentation. Its date
     * is a local time, see {@link #getTimeZoneBias()}. A comment of this kind cannot be
     * resolved.
     *
     * @return a view of this comment
     * @since 6.1.0
     */
    public ThreadedComment asThreadedComment() {
        return new ThreadedView(this);
    }

    private static final class ThreadedView implements ThreadedComment {
        private final XSLFComment comment;

        ThreadedView(XSLFComment comment) {
            this.comment = comment;
        }

        @Override
        public String getId() {
            return comment.comment.getAuthorId() + ":" + comment.comment.getIdx();
        }

        @Override
        public String getAuthor() {
            CTCommentAuthor author = comment.authors == null
                    ? null : comment.authors.getAuthorById(comment.comment.getAuthorId());
            return author == null ? null : author.getName();
        }

        @Override
        public String getText() {
            return comment.getText();
        }

        @Override
        public LocalDateTime getLocalDateTime() {
            return POIXMLDateTimes.toLocalDateTime(comment.comment.xgetDt());
        }

        @Override
        public boolean isReply() {
            return comment.isReply();
        }

        @Override
        public ThreadedComment getParent() {
            XSLFComment parent = comment.getParent();
            return parent == null ? null : parent.asThreadedComment();
        }

        @Override
        public List<ThreadedComment> getReplies() {
            List<ThreadedComment> replies = new ArrayList<>();
            for (XSLFComment reply : comment.getReplies()) {
                replies.add(reply.asThreadedComment());
            }
            return Collections.unmodifiableList(replies);
        }

        @Override
        public boolean isResolved() {
            return false;
        }
    }

    /**
     * Adds a comment to a comments part, with the current time as its date
     */
    static XSLFComment create(XSLFComments comments, XSLFCommentAuthors authors, String author, String text) {
        CTCommentAuthor ctAuthor = authors.getOrCreateAuthor(author);
        // the index of a comment counts the comments of its author in the presentation
        long idx = ctAuthor.getLastIdx() + 1;
        ctAuthor.setLastIdx(idx);

        CTComment comment = comments.getCTCommentsList().addNewCm();
        comment.setAuthorId(ctAuthor.getId());
        comment.setIdx(idx);
        // as PowerPoint, the date is a local time without a zone, and the threading info says
        // how far that is from UTC: UTC = local time + bias
        ZonedDateTime now = ZonedDateTime.now(LocaleUtil.getUserTimeZone().toZoneId())
                .truncatedTo(ChronoUnit.MILLIS);
        XmlDateTime dt = XmlDateTime.Factory.newInstance();
        dt.setStringValue(DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(now));
        comment.xsetDt(dt);
        CTPoint2D pos = comment.addNewPos();
        pos.setX(0);
        pos.setY(0);
        comment.setText(text == null ? "" : text);
        CTCommentThreading threading = POIXMLExtensionLists.add(comment.addNewExtLst(),
                THREADING_URI, THREADING_INFO, CTCommentThreading.class);
        threading.setTimeZoneBias(-now.getOffset().getTotalSeconds() / 60);
        return new XSLFComment(comment, authors, comments);
    }

    /**
     * Makes this comment, which was created as a copy of another, have the date and the
     * place of the other
     */
    void copyDateAndOffset(XSLFComment src) {
        if (src.comment.isSetDt()) {
            comment.xsetDt(src.comment.xgetDt());
        } else if (comment.isSetDt()) {
            comment.unsetDt();
        }
        if (src.comment.getPos() != null) {
            comment.setPos((CTPoint2D) src.comment.getPos().copy());
        }
        // the date is a local time, which the bias makes a time
        Integer bias = src.getTimeZoneBias();
        CTCommentThreading threading = getThreading(comment);
        if (threading != null) {
            if (bias != null) {
                threading.setTimeZoneBias(bias);
            } else if (threading.isSetTimeZoneBias()) {
                threading.unsetTimeZoneBias();
            }
        }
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

    /**
     * Sets the author of the comment. As the index of a comment counts the comments of its
     * author, a comment that changes author gets the next index of its new author, and its
     * replies follow it.
     *
     * @param author the name of the author, who is added to the authors of the presentation
     *        if not there
     */
    @Override
    public void setAuthor(final String author) {
        if (author == null) {
            throw new IllegalArgumentException("author must not be null");
        }
        // an author that is not found is added
        CTCommentAuthor ctAuthor = authors.getOrCreateAuthor(author);
        if (ctAuthor.getId() == comment.getAuthorId()) {
            return;
        }
        // with its old index the comment could be taken for another comment of the new author,
        // as replies find the comment they are to by author and index
        long idx = ctAuthor.getLastIdx() + 1;
        ctAuthor.setLastIdx(idx);
        if (comments != null) {
            for (CTComment other : comments.getCTCommentsList().getCmArray()) {
                CTParentCommentIdentifier parentCm = other == comment ? null : getParentCm(other);
                if (parentCm != null && parentCm.getAuthorId() == comment.getAuthorId()
                        && parentCm.getIdx() == comment.getIdx()) {
                    parentCm.setAuthorId(ctAuthor.getId());
                    parentCm.setIdx(idx);
                }
            }
        }
        comment.setAuthorId(ctAuthor.getId());
        comment.setIdx(idx);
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
