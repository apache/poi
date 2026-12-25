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

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;
import static org.apache.poi.xssf.usermodel.XSSFRelation.NS_PRESENTATIONML;

import java.awt.Graphics2D;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTCommentRelationship;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.ooxml.util.POIXMLExtensionLists;
import org.apache.poi.ooxml.util.DocumentHelper;
import org.apache.poi.openxml4j.opc.PackageNamespaces;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.sl.draw.DrawFactory;
import org.apache.poi.sl.draw.Drawable;
import org.apache.poi.sl.usermodel.Notes;
import org.apache.poi.sl.usermodel.Placeholder;
import org.apache.poi.sl.usermodel.Slide;
import org.apache.poi.util.Beta;
import org.apache.poi.util.NotImplemented;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGroupShapeProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGroupTransform2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTNonVisualDrawingProps;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPoint2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPositiveSize2D;
import org.openxmlformats.schemas.presentationml.x2006.main.CTBackground;
import org.openxmlformats.schemas.presentationml.x2006.main.CTComment;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommentAuthor;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommentList;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommonSlideData;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCustomerDataList;
import org.openxmlformats.schemas.presentationml.x2006.main.CTGroupShape;
import org.openxmlformats.schemas.presentationml.x2006.main.CTGroupShapeNonVisual;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlide;
import org.openxmlformats.schemas.presentationml.x2006.main.SldDocument;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;

@Beta
public final class XSLFSlide extends XSLFSheet
implements Slide<XSLFShape,XSLFTextParagraph> {
    private static final String COMMENT_REL_URI = "{6950BFC3-D8DA-4A85-94F7-54DA5524770B}";
    private static final QName COMMENT_REL = new QName(
            "http://schemas.microsoft.com/office/powerpoint/2018/8/main", "commentRel", "p188");

    private final CTSlide _slide;
    private XSLFSlideLayout _layout;
    private XSLFComments _comments;
    private XSLFCommentAuthors _commentAuthors;
    private XSLFNotes _notes;

    /**
     * Create a new slide
     */
    XSLFSlide() {
        super();
        _slide = prototype();
    }

    /**
     * Construct a SpreadsheetML slide from a package part
     *
     * @param part the package part holding the slide data,
     * the content type must be {@code application/vnd.openxmlformats-officedocument.slide+xml}
     *
     * @since 3.14-Beta1
     */
    XSLFSlide(PackagePart part) throws IOException, XmlException {
        super(part);

        Document _doc;
        try (InputStream stream = getPackagePart().getInputStream()) {
            _doc = DocumentHelper.readDocument(stream);
        } catch (SAXException e) {
            throw new IOException(e);
        }

        // before the XML is made into a slide, which takes a call per level as well
        checkNodeDepth(_doc.getDocumentElement());

        SldDocument doc = SldDocument.Factory.parse(_doc, DEFAULT_XML_OPTIONS);
        _slide = doc.getSld();
    }

    private static CTSlide prototype(){
        CTSlide ctSlide = CTSlide.Factory.newInstance();
        CTCommonSlideData cSld = ctSlide.addNewCSld();
        CTGroupShape spTree = cSld.addNewSpTree();

        CTGroupShapeNonVisual nvGrpSpPr = spTree.addNewNvGrpSpPr();
        CTNonVisualDrawingProps cnvPr = nvGrpSpPr.addNewCNvPr();
        cnvPr.setId(1);
        cnvPr.setName("");
        nvGrpSpPr.addNewCNvGrpSpPr();
        nvGrpSpPr.addNewNvPr();

        CTGroupShapeProperties grpSpr = spTree.addNewGrpSpPr();
        CTGroupTransform2D xfrm = grpSpr.addNewXfrm();
        CTPoint2D off = xfrm.addNewOff();
        off.setX(0);
        off.setY(0);
        CTPositiveSize2D ext = xfrm.addNewExt();
        ext.setCx(0);
        ext.setCy(0);
        CTPoint2D choff = xfrm.addNewChOff();
        choff.setX(0);
        choff.setY(0);
        CTPositiveSize2D chExt = xfrm.addNewChExt();
        chExt.setCx(0);
        chExt.setCy(0);
        ctSlide.addNewClrMapOvr().addNewMasterClrMapping();
        return ctSlide;
    }

    @Override
    public CTSlide getXmlObject() {
        return _slide;
    }

    @Override
    protected String getRootElementName(){
        return "sld";
    }

    @SuppressWarnings({"WeakerAccess", "ProtectedMemberInFinalClass"})
    protected void removeChartRelation(XSLFChart chart) {
        removeRelation(chart);
    }

    @SuppressWarnings({"WeakerAccess", "ProtectedMemberInFinalClass"})
    protected void removeLayoutRelation(XSLFSlideLayout layout) {
        removeRelation(layout, false);
    }

    @Override
    public XSLFSlideLayout getMasterSheet(){
        return getSlideLayout();
    }

    @Override
    public XSLFSlideLayout getSlideLayout(){
        if(_layout == null){
            for (POIXMLDocumentPart p : getRelations()) {
                if (p instanceof XSLFSlideLayout layout){
                    _layout = layout;
                }
            }
        }
        if(_layout == null) {
            throw new IllegalArgumentException("SlideLayout was not found for " + this);
        }
        return _layout;
    }

    public XSLFSlideMaster getSlideMaster(){
        return getSlideLayout().getSlideMaster();
    }

    /**
     * @return the comments part or {@code null} if there weren't any comments
     * @since 4.0.0
     */
    @SuppressWarnings("WeakerAccess")
    public XSLFComments getCommentsPart() {
        if(_comments == null) {
            for (POIXMLDocumentPart p : getRelations()) {
                if (p instanceof XSLFComments comments) {
                    _comments = comments;
                    break;
                }
            }
        }

        return _comments;
    }

    /**
     * @return the comment authors part or {@code null} if there weren't any comments
     * @since 4.0.0
     */
    @SuppressWarnings("WeakerAccess")
    public XSLFCommentAuthors getCommentAuthorsPart() {
        if(_commentAuthors == null) {
            // first scan the slide relations
            for (POIXMLDocumentPart p : getRelations()) {
                if (p instanceof XSLFCommentAuthors authors) {
                    _commentAuthors = authors;
                    return _commentAuthors;
                }
            }
            // then scan the presentation relations
            for (POIXMLDocumentPart p : getSlideShow().getRelations()) {
                if (p instanceof XSLFCommentAuthors authors) {
                    _commentAuthors = authors;
                    return _commentAuthors;
                }
            }
        }

        return _commentAuthors;
    }

    /**
     * Adds a comment of the older kind to the slide, with the current time as its date. It is
     * at the top left of the slide, see {@link XSLFComment#setOffset(java.awt.geom.Point2D)}.
     * PowerPoint 365 writes modern comments instead in new presentations, but still reads and
     * adds to comments of this kind.
     *
     * @param author the name of the author of the comment, who is added to the authors of the
     *        presentation if not there
     * @param text the text of the comment
     * @return the comment
     * @see XSLFComment#createReply(String, String)
     * @since 6.1.0
     */
    public XSLFComment createComment(String author, String text) {
        XSLFCommentAuthors authors = getCommentAuthorsPart();
        if (authors == null) {
            authors = getSlideShow().createCommentAuthors();
            _commentAuthors = authors;
        }
        XSLFComments part = getCommentsPart();
        if (part == null) {
            part = (XSLFComments) createRelationship(XSLFRelation.COMMENTS, XSLFFactory.getInstance(),
                    getSlideShow().findNextAvailableFileNameIndex(XSLFRelation.COMMENTS));
            _comments = part;
        }
        return XSLFComment.create(part, authors, author, text);
    }


    /**
     * Removes a comment of the older kind from the slide. The replies to a comment are
     * removed with it. The comments part of the slide is removed with its last comment.
     * The author stays in the authors of the presentation, as PowerPoint leaves it.
     *
     * @param comment a comment of this slide, or a reply to one
     * @return whether the comment was a comment of this slide
     * @see #getComments()
     * @since 6.1.0
     */
    public boolean removeComment(XSLFComment comment) {
        XSLFComments part = getCommentsPart();
        if (part == null || comment == null) {
            return false;
        }
        CTCommentList list = part.getCTCommentsList();
        CTComment[] all = list.getCmArray();
        Set<CTComment> remove = Collections.newSetFromMap(new IdentityHashMap<>());
        for (CTComment cm : all) {
            if (cm == comment.getCTComment()) {
                remove.add(cm);
                for (XSLFComment reply : new XSLFComment(cm, comment.authors, part).getReplies()) {
                    remove.add(reply.getCTComment());
                }
                break;
            }
        }
        if (remove.isEmpty()) {
            return false;
        }
        for (int i = all.length - 1; i >= 0; i--) {
            if (remove.contains(all[i])) {
                list.removeCm(i);
            }
        }
        if (list.sizeOfCmArray() == 0) {
            removeRelation(part);
            _comments = null;
        }
        return true;
    }

    /**
     * Gets the modern comments of the slide: the comments as PowerPoint 365 writes them, with
     * their replies and whether they are resolved. They are not among the comments that
     * {@link #getComments()} returns, which are those of the older kind.
     *
     * @return the comments that start a thread, in the order of the presentation, not
     *         modifiable, empty if the slide has none
     * @see XSLFModernComment#getReplies()
     * @since 6.1.0
     */
    public List<XSLFModernComment> getModernComments() {
        List<XSLFModernComment> comments = new ArrayList<>();
        for (XSLFModernComments part : getModernCommentsParts()) {
            comments.addAll(part.getComments(getSlideShow(), this));
        }
        return Collections.unmodifiableList(comments);
    }

    /**
     * Adds a modern comment to the slide: a comment as PowerPoint 365 writes it, on the slide
     * as a whole, with the current time as its date. Versions of PowerPoint before 365 do not
     * show modern comments.
     *
     * @param author the name of the author of the comment, who is added to the authors of the
     *        presentation if not there
     * @param text the text of the comment, of which each line is a paragraph
     * @return the comment
     * @throws IllegalStateException if the slide has comments, or the presentation authors,
     *         that could not be read
     * @see XSLFModernComment#createReply(String, String)
     * @see #createComment(String, String)
     * @since 6.1.0
     */
    public XSLFModernComment createModernComment(String author, String text) {
        return XSLFModernComment.create(modernCommentsPart(), this, slideId(), getCreationId(), author, text,
                null, -1, 0);
    }

    /**
     * Adds a modern comment on a shape of the slide, with the current time as its date.
     * PowerPoint shows the comment at the shape, and marks the shape when the comment is
     * selected.
     *
     * @param author the name of the author of the comment, who is added to the authors of the
     *        presentation if not there
     * @param text the text of the comment, of which each line is a paragraph
     * @param shape a shape of this slide, which can be one of a group: a shape with or
     *        without text, a picture, a connector, a group, or a table or another graphic frame
     * @return the comment
     * @throws IllegalArgumentException if the shape is not one of this slide, or is of a kind
     *         that a comment cannot be on, such as a cell of a table
     * @throws IllegalStateException if the slide has comments, or the presentation authors,
     *         that could not be read
     * @see XSLFModernComment#getAnchorShape()
     * @since 6.1.0
     */
    public XSLFModernComment createModernComment(String author, String text, XSLFShape shape) {
        Objects.requireNonNull(shape, "shape");
        return XSLFModernComment.create(modernCommentsPart(), this, slideId(), getCreationId(), author, text,
                shape, -1, 0);
    }

    /**
     * Adds a modern comment on a part of the text of a shape of the slide, with the current
     * time as its date. PowerPoint marks that text when the comment is selected.
     * <p>
     * The characters of the text of a shape are counted from 0, with one for the end of each
     * paragraph but the last, and one for a line break. The comment does not follow the text
     * when the text before it is changed with this library.
     *
     * @param author the name of the author of the comment, who is added to the authors of the
     *        presentation if not there
     * @param text the text of the comment, of which each line is a paragraph
     * @param shape a shape with text of this slide, which can be one of a group, but not a cell
     *        of a table
     * @param start the index of the first character that the comment is on
     * @param length the number of characters that the comment is on
     * @return the comment
     * @throws IllegalArgumentException if the shape is not one of this slide or is a cell of a
     *         table, or if the text of the shape has not all the characters
     * @throws IllegalStateException if the slide has comments, or the presentation authors,
     *         that could not be read
     * @see XSLFModernComment#getAnchorText()
     * @since 6.1.0
     */
    public XSLFModernComment createModernComment(String author, String text, XSLFTextShape shape, int start, int length) {
        Objects.requireNonNull(shape, "shape");
        if (start < 0) {
            throw new IllegalArgumentException("The text that a comment is on cannot start at " + start);
        }
        return XSLFModernComment.create(modernCommentsPart(), this, slideId(), getCreationId(), author, text,
                shape, start, length);
    }

    /**
     * Removes a modern comment from the slide. The replies to a comment are removed with it.
     * The comments part of the slide is removed with its last comment. The author stays in the
     * authors of the presentation, as PowerPoint leaves it.
     *
     * @param comment a modern comment of this slide, or a reply to one
     * @return whether the comment was a comment of this slide
     * @see #getModernComments()
     * @since 6.1.0
     */
    public boolean removeModernComment(XSLFModernComment comment) {
        for (XSLFModernComments part : getModernCommentsParts()) {
            if (part.remove(comment)) {
                if (part.getCTCommentList().sizeOfCmArray() == 0) {
                    removeModernCommentsPart(part);
                }
                return true;
            }
        }
        return false;
    }

    /**
     * @return the first modern comments part of the slide that could be read, which is added
     *         if the slide has no modern comments part
     */
    private XSLFModernComments modernCommentsPart() {
        List<XSLFModernComments> parts = getModernCommentsParts();
        for (XSLFModernComments part : parts) {
            if (part.getCTCommentList() != null) {
                return part;
            }
        }
        if (!parts.isEmpty()) {
            throw new IllegalStateException("The comments of the slide could not be read, so none can be added");
        }
        RelationPart rp = createRelationship(XSLFRelation.MODERN_COMMENTS, XSLFFactory.getInstance(),
                getSlideShow().findNextAvailableFileNameIndex(XSLFRelation.MODERN_COMMENTS), false);
        // as PowerPoint, the slide says which of its relationships is to its comments
        POIXMLExtensionLists.add(_slide.isSetExtLst() ? _slide.getExtLst() : _slide.addNewExtLst(),
                COMMENT_REL_URI, COMMENT_REL, CTCommentRelationship.class).setId(rp.getRelationship().getId());
        return rp.getDocumentPart();
    }

    private void removeModernCommentsPart(XSLFModernComments part) {
        String relId = getRelationId(part);
        removeRelation(part);
        if (_slide.isSetExtLst()) {
            CTCommentRelationship rel;
            while ((rel = POIXMLExtensionLists.find(_slide.getExtLst(), CTCommentRelationship.class)) != null
                    && (relId == null || relId.equals(rel.getId()))) {
                try (XmlCursor cursor = rel.newCursor()) {
                    cursor.toParent();
                    cursor.removeXml();
                }
            }
            if (_slide.getExtLst().sizeOfExtArray() == 0) {
                _slide.unsetExtLst();
            }
        }
    }

    private long slideId() {
        Long id = getSlideShow().getSlideId(this);
        if (id == null) {
            throw new IllegalStateException("The slide is not a slide of the presentation");
        }
        return id;
    }

    /**
     * @return the id that PowerPoint gave the slide when it was created
     *         ({@code p14:creationId}), which what refers to the slide gives with the id the
     *         presentation has for it; 0 if the slide has none
     */
    private long getCreationId() {
        XmlObject[] ids = _slide.getCSld().selectPath(
                "declare namespace p14='http://schemas.microsoft.com/office/powerpoint/2010/main' "
                + "$this/*/*/p14:creationId");
        if (ids.length > 0) {
            try (XmlCursor cursor = ids[0].newCursor()) {
                String val = cursor.getAttributeText(new QName("val"));
                return val == null ? 0 : Long.parseLong(val.trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

    /**
     * @return the modern comments parts of the slide, which PowerPoint writes one of, not
     *         modifiable, empty if the slide has none
     * @since 6.1.0
     */
    public List<XSLFModernComments> getModernCommentsParts() {
        List<XSLFModernComments> parts = new ArrayList<>();
        for (POIXMLDocumentPart p : getRelations()) {
            if (p instanceof XSLFModernComments modern) {
                parts.add(modern);
            }
        }
        return Collections.unmodifiableList(parts);
    }

    /**
     * Gets the section of the presentation the slide is in.
     *
     * @return the section, or {@code null} if the presentation has no sections or none of them
     *         has the slide
     * @see XMLSlideShow#getSections()
     * @since 6.1.0
     */
    public XSLFSection getSection() {
        XMLSlideShow slideShow = getSlideShow();
        Long slideId = slideShow.getSlideId(this);
        if (slideId != null) {
            for (XSLFSection section : slideShow.getSections()) {
                if (section.hasSlideId(slideId)) {
                    return section;
                }
            }
        }
        return null;
    }

    @Override
    public List<XSLFComment> getComments() {
        final List<XSLFComment> comments = new ArrayList<>();
        final XSLFComments xComments = getCommentsPart();
        final XSLFCommentAuthors xAuthors = getCommentAuthorsPart();
        if (xComments != null) {
            for (final CTComment xc : xComments.getCTCommentsList().getCmArray()) {
                comments.add(new XSLFComment(xc, xAuthors, xComments));
            }
        }

        return comments;
    }

    @Override
    public XSLFNotes getNotes() {
        if(_notes == null) {
            for (POIXMLDocumentPart p : getRelations()) {
                if (p instanceof XSLFNotes notes){
                    _notes = notes;
                }
            }
        }
        if(_notes == null) {
            // This slide lacks notes
            // Not all have them, sorry...
            return null;
        }
        return _notes;
    }

    public XSLFNotes removeNotes(XSLFNotesMaster master) {
        XSLFNotes notesForSlide = getNotes();
        if (notesForSlide == null) {
            // No notes to remove.
            return null;
        }

        notesForSlide.removeRelations(this, master);
        removeRelation(notesForSlide);

        _notes = null;

        return notesForSlide;
    }

    @Override
    public String getTitle(){
        XSLFTextShape txt = getTextShapeByType(Placeholder.TITLE);
        return txt == null ? null : txt.getText();
    }

    @Override
    public XSLFTheme getTheme(){
        return getSlideLayout().getSlideMaster().getTheme();
    }

    /**
     *
     * @return the information about background appearance of this slide
     */
    @Override
    public XSLFBackground getBackground() {
        if(_slide.getCSld() != null &&
                _slide.getCSld().getBg() != null) {
            return new XSLFBackground(_slide.getCSld().getBg(), this);
        } else {
            return getMasterSheet().getBackground();
        }
    }

    @Override
    public boolean getFollowMasterGraphics(){
        return _slide.getShowMasterSp();
    }

    /**
     *
     * @param value whether shapes on the master slide should be shown or not.
     */
    @SuppressWarnings("WeakerAccess")
    public void setFollowMasterGraphics(boolean value){
        _slide.setShowMasterSp(value);
    }


    @Override
    public boolean getFollowMasterObjects() {
        return getFollowMasterGraphics();
    }

    @Override
    public void setFollowMasterObjects(boolean follow) {
        setFollowMasterGraphics(follow);
    }

    @Override
    public XSLFSlide importContent(XSLFSheet src){
        if (src instanceof XSLFSlide other && other != this && other.getSlideShow() != getSlideShow()) {
            // before the content is copied, for its links to the slide itself
            getSlideShow().slideImported(other, this);
        }
        super.importContent(src);
        if (!(src instanceof XSLFSlide srcSlide)) {
            return this;
        }

        XSLFNotes srcNotes = srcSlide.getNotes();
        if (srcNotes != null) {
            getSlideShow().getNotesSlide(this).importContent(srcNotes);
        }

        importSlideProperties(srcSlide);
        importTagsAndControls(srcSlide);
        importComments(srcSlide);
        importModernComments(srcSlide);

        // only copy direct backgrounds - not backgrounds of master sheet
        CTBackground bgOther = srcSlide._slide.getCSld().getBg();
        if (bgOther == null) {
            return this;
        }

        CTBackground bgThis = _slide.getCSld().getBg();
        // remove existing background
        if (bgThis != null) {
            if (bgThis.isSetBgPr() && bgThis.getBgPr().isSetBlipFill()) {
                String oldId = bgThis.getBgPr().getBlipFill().getBlip().getEmbed();
                removeRelation(oldId);
            }
            _slide.getCSld().unsetBg();
        }

        bgThis = (CTBackground)_slide.getCSld().addNewBg().set(bgOther);

        if(bgOther.isSetBgPr() && bgOther.getBgPr().isSetBlipFill()){
            String idOther = bgOther.getBgPr().getBlipFill().getBlip().getEmbed();
            String idThis = importBlip(idOther, src);
            bgThis.getBgPr().getBlipFill().getBlip().setEmbed(idThis);

        }

        return this;
    }

    /**
     * Copies what a slide has apart from its shapes, notes and background: whether it is
     * hidden, whether it shows the shapes of its master, its colour mapping, its transition
     * and its animations. The animations refer to shapes by their ids, which copied shapes keep.
     */
    private void importSlideProperties(XSLFSlide src) {
        CTSlide from = src._slide;
        if (from.isSetShow()) {
            _slide.setShow(from.getShow());
        } else if (_slide.isSetShow()) {
            _slide.unsetShow();
        }
        if (from.isSetShowMasterSp()) {
            _slide.setShowMasterSp(from.getShowMasterSp());
        } else if (_slide.isSetShowMasterSp()) {
            _slide.unsetShowMasterSp();
        }
        if (from.isSetClrMapOvr()) {
            _slide.setClrMapOvr(from.getClrMapOvr());
        }

        // a transition or the animations can be in a mc:AlternateContent, which is not in the schema
        List<XmlObject> old = new ArrayList<>();
        try (XmlCursor cur = _slide.newCursor()) {
            for (boolean b = cur.toFirstChild(); b; b = cur.toNextSibling()) {
                if (isTransitionOrTiming(cur.getName())) {
                    old.add(cur.getObject());
                }
            }
        }
        for (XmlObject xo : old) {
            try (XmlCursor cur = xo.newCursor()) {
                cur.removeXml();
            }
        }
        int copied = 0;
        try (XmlCursor fromCur = from.newCursor(); XmlCursor toCur = _slide.newCursor()) {
            // they are before the extension list, which is last
            if (!toCur.toChild(NS_PRESENTATIONML, "extLst")) {
                toCur.toEndToken();
            }
            for (boolean b = fromCur.toFirstChild(); b; b = fromCur.toNextSibling()) {
                if (isTransitionOrTiming(fromCur.getName())) {
                    fromCur.copyXml(toCur);
                    copied++;
                    // the prefixes that a mc:Choice requires are declared on the slide
                    declareRequiredNamespaces(fromCur);
                }
            }
        }
        if (copied == 0) {
            return;
        }
        // a transition can have a sound, and animations can have media
        XSLFRelationImporter importer = new XSLFRelationImporter(src, this);
        try (XmlCursor cur = _slide.newCursor()) {
            for (boolean b = cur.toFirstChild(); b; b = cur.toNextSibling()) {
                if (isTransitionOrTiming(cur.getName())) {
                    importer.all(cur.getObject());
                }
            }
        }
    }

    /**
     * Replaces the tags and the ActiveX controls of this slide by copies of those of
     * another slide
     */
    private void importTagsAndControls(XSLFSlide src) {
        if (src == this) {
            return;
        }
        CTCommonSlideData from = src._slide.getCSld();
        CTCommonSlideData to = _slide.getCSld();

        if (to.isSetCustDataLst()) {
            CTCustomerDataList old = to.getCustDataLst();
            if (old.isSetTags()) {
                removeRelationAndUnusedPart(old.getTags().getId());
            }
            to.unsetCustDataLst();
        }
        // the tags only: other customer data is custom xml of the presentation
        if (from.isSetCustDataLst() && from.getCustDataLst().isSetTags()
                && src.getRelationById(from.getCustDataLst().getTags().getId()) instanceof XSLFTags tags
                && tags.getCTTagList() != null) {
            createTags().getCTTagList().set(tags.getCTTagList());
        }

        // the controls can be in a mc:AlternateContent, which is not in the schema
        if (to.isSetControls()) {
            to.unsetControls();
        }
        if (!from.isSetControls()) {
            return;
        }
        try (XmlCursor fromCur = from.getControls().newCursor(); XmlCursor toCur = to.newCursor()) {
            // they are before the extension list, which is last
            if (!toCur.toChild(NS_PRESENTATIONML, "extLst")) {
                toCur.toEndToken();
            }
            fromCur.copyXml(toCur);
            declareRequiredNamespaces(fromCur);
        }
        // a control has a part of its own, a picture to show for it, and a shape of a VML drawing
        new XSLFRelationImporter(src, this).all(to.getControls());
    }

    private static boolean isTransitionOrTiming(QName name) {
        String local = name.getLocalPart();
        return (NS_PRESENTATIONML.equals(name.getNamespaceURI()) && ("transition".equals(local) || "timing".equals(local)))
                || (PackageNamespaces.MARKUP_COMPATIBILITY.equals(name.getNamespaceURI()) && "AlternateContent".equals(local));
    }

    /**
     * Declares on this slide the namespaces of the prefixes that the {@code mc:Choice} elements
     * in an element of another slide require: a prefix that is only in the value of an
     * attribute is not declared for a copy of the element.
     *
     * @param from at the start of the element of the other slide
     */
    private void declareRequiredNamespaces(XmlCursor from) {
        Map<String, String> required = new LinkedHashMap<>();
        try (XmlCursor cur = from.newCursor()) {
            cur.selectPath("declare namespace mc='" + PackageNamespaces.MARKUP_COMPATIBILITY + "' $this//mc:Choice");
            while (cur.toNextSelection()) {
                String requires = cur.getAttributeText(new QName("Requires"));
                for (String prefix : requires == null ? new String[0] : requires.trim().split("\\s+")) {
                    String namespace = prefix.isEmpty() ? null : cur.namespaceForPrefix(prefix);
                    if (namespace != null) {
                        required.put(prefix, namespace);
                    }
                }
            }
        }
        try (XmlCursor cur = _slide.newCursor()) {
            for (Map.Entry<String, String> e : required.entrySet()) {
                if (cur.namespaceForPrefix(e.getKey()) == null) {
                    cur.push();
                    cur.toNextToken();
                    cur.insertNamespace(e.getKey(), e.getValue());
                    cur.pop();
                }
            }
        }
    }

    /**
     * Replaces the comments of the older kind of this slide by copies of those of another
     * slide, with their replies
     */
    private void importComments(XSLFSlide src) {
        if (src == this) {
            return;
        }
        // the comments this slide had go, as its shapes do
        for (XSLFComment comment : getComments()) {
            removeComment(comment);
        }
        Map<String, XSLFComment> copies = new HashMap<>();
        for (XSLFComment comment : src.getComments()) {
            CTCommentAuthor author = comment.authors == null
                    ? null : comment.authors.getAuthorById(comment.getCTComment().getAuthorId());
            String name = author == null || author.getName() == null ? "" : author.getName();
            XSLFComment parent = comment.getParent();
            XSLFComment parentCopy = parent == null ? null : copies.get(commentKey(parent));
            XSLFComment copy = parentCopy == null
                    ? createComment(name, comment.getText()) : parentCopy.createReply(name, comment.getText());
            copy.copyDateAndOffset(comment);
            copies.put(commentKey(comment), copy);
        }
    }

    /**
     * Replaces the modern comments of this slide by copies of those of another slide
     */
    private void importModernComments(XSLFSlide src) {
        if (src == this) {
            return;
        }
        for (XSLFModernComments part : getModernCommentsParts()) {
            removeModernCommentsPart(part);
        }
        XSLFModernComments dst = null;
        for (XSLFModernComments part : src.getModernCommentsParts()) {
            for (XSLFModernComment comment : part.getComments(src.getSlideShow())) {
                if (dst == null) {
                    dst = modernCommentsPart();
                }
                dst.importComment(comment, part, src.getSlideShow(), getSlideShow(), slideId(), getCreationId());
            }
        }
    }

    private static String commentKey(XSLFComment comment) {
        return comment.getCTComment().getAuthorId() + ":" + comment.getCTComment().getIdx();
    }

    /**
     * @return always returns false
     */
    @Override
    public boolean getFollowMasterBackground() {
        return false;
    }

    /**
     * This method is not yet supported.
     *
     * @throws UnsupportedOperationException this method is not yet supported
     */
    @Override
    @NotImplemented
    public void setFollowMasterBackground(boolean follow) {
        // not implemented ... also not in the specs
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean getFollowMasterColourScheme() {
        return false;
    }

    /**
     * This method is not yet supported.
     *
     * @throws UnsupportedOperationException this method is not yet supported
     */
    @Override
    @NotImplemented
    public void setFollowMasterColourScheme(boolean follow) {
        // not implemented ... only for OLE objects in the specs
        throw new UnsupportedOperationException();
    }

    /**
     * This method is not yet supported.
     *
     * @throws UnsupportedOperationException this method is not yet supported
     */
    @Override
    @NotImplemented
    public void setNotes(Notes<XSLFShape,XSLFTextParagraph> notes) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int getSlideNumber() {
        int idx = getSlideShow().getSlides().indexOf(this);
        return (idx == -1) ? idx : idx+1;
    }

    /**
     * Render this sheet into the supplied graphics object
     *
     * @param graphics the graphics context to draw to
     */
    @Override
    public void draw(Graphics2D graphics){
        DrawFactory drawFact = DrawFactory.getInstance(graphics);
        Drawable draw = drawFact.getDrawable(this);
        draw.draw(graphics);
    }

    @Override
    public void setHidden(boolean hidden) {
        CTSlide sld = getXmlObject();
        if (hidden) {
            sld.setShow(false);
        } else {
            // if the attribute does not exist, the slide is shown
            if (sld.isSetShow()) {
                sld.unsetShow();
            }
        }
    }

    @Override
    public boolean isHidden() {
        CTSlide sld = getXmlObject();
        return sld.isSetShow() && !sld.getShow();
    }

    @Override
    public String getSlideName() {
        final CTCommonSlideData cSld = getXmlObject().getCSld();
        return cSld.isSetName() ? cSld.getName() : "Slide"+getSlideNumber();
    }

    @Override
    String mapSchemeColor(String schemeColor) {
        return mapSchemeColor(_slide.getClrMapOvr(), schemeColor);
    }
}
