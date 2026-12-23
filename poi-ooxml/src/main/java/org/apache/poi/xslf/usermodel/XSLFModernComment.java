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
import java.util.Set;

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
    static final String NS_DRAWING_COMMAND = "http://schemas.microsoft.com/office/drawing/2013/main/command";

    private static final QName SHAPE_MONIKER = new QName(NS_DRAWING_COMMAND, "spMk");
    /** the elements that refer to a shape, of each kind, in what a comment is on */
    private static final Set<String> SHAPE_MONIKERS =
            Set.of("spMk", "grpSpMk", "graphicFrameMk", "cxnSpMk", "picMk", "inkMk");

    private static final DateTimeFormatter CREATED_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS", Locale.ROOT);

    private final CTComment comment;
    private final CTCommentReply reply;
    private final XSLFModernComment parent;
    private final XMLSlideShow ppt;
    private final XSLFSlide slide;

    /**
     * What a modern comment is on
     *
     * @since 6.1.0
     */
    public enum AnchorType {
        /** the slide as a whole */
        SLIDE,
        /** a shape of the slide, which can be a picture, a table, a group or another kind */
        SHAPE,
        /** a range of the text of a shape of the slide */
        TEXT,
        /** something else, that this version does not know, or nothing */
        UNKNOWN
    }

    XSLFModernComment(CTComment comment, XMLSlideShow ppt) {
        this(comment, ppt, null);
    }

    /**
     * @param slide the slide the comment is on, {@code null} if it is not known
     */
    XSLFModernComment(CTComment comment, XMLSlideShow ppt, XSLFSlide slide) {
        this.comment = comment;
        this.reply = null;
        this.parent = null;
        this.ppt = ppt;
        this.slide = slide;
    }

    private XSLFModernComment(CTCommentReply reply, XSLFModernComment parent) {
        this.comment = null;
        this.reply = reply;
        this.parent = parent;
        this.ppt = parent.ppt;
        this.slide = parent.slide;
    }

    /**
     * Adds a comment to a comments part, by an author who is added to the authors of the
     * presentation if not there, with the current time as its date
     *
     * @param slide the slide of the comments part
     * @param slideId the id the presentation has for the slide
     * @param creationId the id the slide itself has, 0 if it has none
     * @param shape the shape the comment is on, {@code null} for a comment on the slide
     * @param textStart the index of the first character of the text of the shape that the
     *        comment is on, -1 for a comment on the shape or the slide
     * @param textLength the number of characters that the comment is on
     */
    static XSLFModernComment create(XSLFModernComments part, XSLFSlide slide, long slideId, long creationId,
            String author, String text, XSLFShape shape, int textStart, int textLength) {
        XMLSlideShow ppt = slide.getSlideShow();
        CTCommentList list = part.getCTCommentList();
        if (list == null) {
            throw new IllegalStateException("The comments of the slide could not be read, so none can be added");
        }
        QName moniker = null;
        if (shape != null) {
            if (shape.getSheet() != slide) {
                throw new IllegalArgumentException("The shape is not one of the slide");
            }
            // a shape of a group is referred to as one of the slide is, by its id alone:
            // PowerPoint repairs a presentation that names the groups it is in before it
            moniker = shape instanceof XSLFTableCell ? null : shapeMoniker(shape);
            if (moniker == null) {
                throw new IllegalArgumentException("A comment cannot be on a shape of this kind: " + shape.getClass().getSimpleName());
            }
            if (textStart >= 0) {
                if (!(shape instanceof XSLFTextShape textShape) || !SHAPE_MONIKER.equals(moniker)) {
                    throw new IllegalArgumentException("A comment on text is on the text of a text shape of the slide");
                }
                // without the end of the last paragraph
                int length = Math.max(0, plainText(textShape).length() - 1);
                if (textLength < 0 || (long) textStart + textLength > length) {
                    throw new IllegalArgumentException("The characters " + textStart + " to " + ((long) textStart + textLength)
                            + " are not all in the text of the shape, which has " + length);
                }
            }
        }
        CTAuthor ctAuthor = ppt.createAuthors().getOrCreateAuthor(author);
        CTComment ct = list.addNewCm();
        ct.setId(XSLFAuthors.newId());
        ct.setAuthorId(ctAuthor.getId());
        // what the comment is on, as PowerPoint writes it
        try (XmlCursor cursor = ct.newCursor()) {
            cursor.toEndToken();
            if (shape == null) {
                cursor.beginElement(new QName(NS_COMMAND, "sldMkLst", "pc"));
                cursor.insertNamespace("pc", NS_COMMAND);
            } else {
                cursor.beginElement(new QName(NS_DRAWING_COMMAND, textStart >= 0 ? "txMkLst" : "deMkLst", "ac"));
                cursor.insertNamespace("ac", NS_DRAWING_COMMAND);
                cursor.insertNamespace("pc", NS_COMMAND);
            }
            cursor.insertElement(new QName(NS_COMMAND, "docMk", "pc"));
            cursor.beginElement(new QName(NS_COMMAND, "sldMk", "pc"));
            cursor.insertAttributeWithValue("cId", Long.toString(creationId));
            cursor.insertAttributeWithValue("sldId", Long.toString(slideId));
            cursor.toNextToken();
            if (shape != null) {
                cursor.beginElement(new QName(NS_DRAWING_COMMAND, moniker.getLocalPart(), "ac"));
                cursor.insertAttributeWithValue("id", Integer.toUnsignedString(shape.getShapeId()));
                String shapeCreationId = shapeCreationId(shape);
                if (shapeCreationId != null) {
                    cursor.insertAttributeWithValue("creationId", shapeCreationId);
                }
                cursor.toNextToken();
            }
            if (textStart >= 0) {
                cursor.beginElement(new QName(NS_DRAWING_COMMAND, "txMk", "ac"));
                cursor.insertAttributeWithValue("cp", Integer.toString(textStart));
                cursor.insertAttributeWithValue("len", Integer.toString(textLength));
                // the text the positions are in: PowerPoint marks the shape, not the text,
                // when the comment does not have this
                String plain = plainText((XSLFTextShape) shape);
                int hash = 0;
                for (int i = 0; i < plain.length(); i++) {
                    hash = (hash << 5) + hash + plain.charAt(i);
                }
                cursor.beginElement(new QName(NS_DRAWING_COMMAND, "context", "ac"));
                cursor.insertAttributeWithValue("len", Integer.toString(plain.length()));
                cursor.insertAttributeWithValue("hash", Integer.toUnsignedString(hash));
            }
        }
        XSLFModernComment comment = new XSLFModernComment(ct, ppt, slide);
        comment.setCreated(Instant.now());
        comment.setText(text);
        return comment;
    }

    /**
     * @return the name of the element that refers to a shape in what a comment is on, by the
     *         kind of the shape; {@code null} for what is not a shape of a slide
     */
    private static QName shapeMoniker(XSLFShape shape) {
        XmlObject xml = shape.getXmlObject();
        if (xml == null || xml.getDomNode() == null) {
            return null;
        }
        String name = xml.getDomNode().getLocalName();
        if (name == null) {
            return null;
        }
        return switch (name) {
            case "sp" -> SHAPE_MONIKER;
            case "grpSp" -> new QName(NS_DRAWING_COMMAND, "grpSpMk");
            case "graphicFrame" -> new QName(NS_DRAWING_COMMAND, "graphicFrameMk");
            case "cxnSp" -> new QName(NS_DRAWING_COMMAND, "cxnSpMk");
            case "pic" -> new QName(NS_DRAWING_COMMAND, "picMk");
            default -> null;
        };
    }

    /**
     * @return the id that PowerPoint gave a shape when it was created ({@code a16:creationId}),
     *         {@code null} if the shape has none
     */
    private static String shapeCreationId(XSLFShape shape) {
        XmlObject[] ids = shape.getXmlObject().selectPath(
                "declare namespace a='http://schemas.openxmlformats.org/drawingml/2006/main' "
                + "declare namespace a16='http://schemas.microsoft.com/office/drawing/2014/main' "
                + "$this/*/*/a:extLst/a:ext/a16:creationId");
        if (ids.length > 0) {
            try (XmlCursor cursor = ids[0].newCursor()) {
                return cursor.getAttributeText(new QName("id"));
            }
        }
        return null;
    }

    /**
     * @return the text of a shape as the positions of a comment on text count it, and as
     *         PowerPoint takes it for the hash of the text: a carriage return at the end of
     *         each paragraph, also the last, and a vertical tab for a line break
     */
    private static String plainText(XSLFTextShape shape) {
        StringBuilder text = new StringBuilder();
        for (XSLFTextParagraph paragraph : shape.getTextParagraphs()) {
            try (XmlCursor cursor = paragraph.getXmlObject().newCursor()) {
                for (boolean more = cursor.toFirstChild(); more; more = cursor.toNextSibling()) {
                    XmlObject child = cursor.getObject();
                    if (child instanceof CTRegularTextRun run) {
                        text.append(run.getT());
                    } else if (child instanceof CTTextField field) {
                        if (field.isSetT()) {
                            text.append(field.getT());
                        }
                    } else if (child instanceof CTTextLineBreak) {
                        text.append('\u000B');
                    }
                }
            }
            text.append('\r');
        }
        return text.toString();
    }

    /**
     * @return the comment that says what the thread is on: this, or the comment this replies to
     */
    private CTComment anchored() {
        return parent == null ? comment : parent.comment;
    }

    /**
     * Gets what the comment is on: the slide, a shape of it, or a part of the text of a
     * shape. A reply is on what the comment it replies to is on.
     *
     * @return the kind of what the comment is on, never {@code null}
     * @see #getAnchorShape()
     * @see #getAnchorTextStart()
     * @since 6.1.0
     */
    public AnchorType getAnchorType() {
        try (XmlCursor cursor = anchored().newCursor()) {
            if (cursor.toFirstChild()) {
                QName name = cursor.getName();
                if (NS_COMMAND.equals(name.getNamespaceURI()) && "sldMkLst".equals(name.getLocalPart())) {
                    return AnchorType.SLIDE;
                }
                if (NS_DRAWING_COMMAND.equals(name.getNamespaceURI())) {
                    if ("deMkLst".equals(name.getLocalPart())) {
                        return AnchorType.SHAPE;
                    }
                    if ("txMkLst".equals(name.getLocalPart())) {
                        return AnchorType.TEXT;
                    }
                }
            }
        }
        return AnchorType.UNKNOWN;
    }

    /**
     * @return the value of an attribute of the last element of that name in what the comment
     *         is on, {@code null} if there is none; with no name, of the last element that
     *         refers to a shape
     */
    private String anchorAttribute(String element, String attribute) {
        AnchorType type = getAnchorType();
        if (type != AnchorType.SHAPE && type != AnchorType.TEXT) {
            return null;
        }
        String value = null;
        try (XmlCursor cursor = anchored().newCursor()) {
            cursor.toFirstChild();
            for (boolean more = cursor.toFirstChild(); more; more = cursor.toNextSibling()) {
                QName name = cursor.getName();
                if (NS_DRAWING_COMMAND.equals(name.getNamespaceURI())
                        && (element == null ? SHAPE_MONIKERS.contains(name.getLocalPart()) : element.equals(name.getLocalPart()))) {
                    value = cursor.getAttributeText(new QName(attribute));
                }
            }
        }
        return value;
    }

    private static int toInt(String value, boolean unsigned) {
        if (value == null) {
            return -1;
        }
        try {
            return unsigned ? Integer.parseUnsignedInt(value.trim()) : Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Gets the id of the shape that the comment is on, or that has the text the comment is
     * on. A shape of that id need not be on the slide: it can have been removed since.
     *
     * @return the id of the shape, as {@link XSLFShape#getShapeId()} gives it; {@code null}
     *         if the comment is not on a shape or its text
     * @see #getAnchorShape()
     * @since 6.1.0
     */
    public Integer getAnchorShapeId() {
        String id = anchorAttribute(null, "id");
        if (id == null) {
            return null;
        }
        try {
            return Integer.parseUnsignedInt(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Gets the shape that the comment is on, or that has the text the comment is on.
     *
     * @return the shape of the slide, which can be one of a group; {@code null} if the
     *         comment is not on a shape or its text, or if the slide has no such shape
     * @see #getAnchorType()
     * @since 6.1.0
     */
    public XSLFShape getAnchorShape() {
        Integer id = getAnchorShapeId();
        return id == null || slide == null ? null : findShape(slide, id);
    }

    private static XSLFShape findShape(XSLFShapeContainer container, int id) {
        for (XSLFShape shape : container.getShapes()) {
            if (shape.getShapeId() == id) {
                return shape;
            }
            if (shape instanceof XSLFGroupShape group) {
                XSLFShape found = findShape(group, id);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /**
     * Gets where the text starts that the comment is on. The characters of the text of a shape
     * are counted with one for the end of each paragraph but the last, and one for a line
     * break.
     *
     * @return the index of the first character, from 0; -1 if the comment is not on text
     * @see #getAnchorText()
     * @since 6.1.0
     */
    public int getAnchorTextStart() {
        return getAnchorType() == AnchorType.TEXT ? toInt(anchorAttribute("txMk", "cp"), false) : -1;
    }

    /**
     * @return the number of characters of the text that the comment is on, counted as
     *         {@link #getAnchorTextStart()} counts them; -1 if the comment is not on text
     * @since 6.1.0
     */
    public int getAnchorTextLength() {
        if (getAnchorTextStart() < 0) {
            return -1;
        }
        String length = anchorAttribute("txMk", "len");
        return length == null ? 0 : Math.max(0, toInt(length, false));
    }

    /**
     * Gets the text that the comment is on, as the shape has it now: if the text of the shape
     * was changed by an application that does not keep the comments with it, this is not
     * the text the comment was made on.
     *
     * @return the text, with a line feed for the end of a paragraph and for a line break;
     *         {@code null} if the comment is not on text, or if the shape is not there or has
     *         not that much text
     * @since 6.1.0
     */
    public String getAnchorText() {
        int start = getAnchorTextStart();
        if (start < 0 || !(getAnchorShape() instanceof XSLFTextShape shape)) {
            return null;
        }
        String text = plainText(shape);
        long end = (long) start + getAnchorTextLength();
        if (end > text.length()) {
            return null;
        }
        return text.substring(start, (int) end).replace('\r', '\n').replace('\u000B', '\n');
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
