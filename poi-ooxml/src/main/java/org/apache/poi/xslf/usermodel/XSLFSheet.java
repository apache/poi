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

import static org.apache.logging.log4j.util.Unbox.box;
import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;
import static org.apache.poi.xssf.usermodel.XSSFRelation.NS_PRESENTATIONML;

import org.openxmlformats.schemas.presentationml.x2006.main.CTCommonSlideData;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCustomerDataList;
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;

import javax.xml.namespace.QName;

import com.zaxxer.sparsebits.SparseBitSet;
import org.apache.logging.log4j.Logger;
import org.apache.poi.POIException;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocument;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageNamespaces;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.sl.draw.DrawFactory;
import org.apache.poi.sl.draw.DrawPictureShape;
import org.apache.poi.sl.draw.Drawable;
import org.apache.poi.sl.usermodel.PictureData;
import org.apache.poi.sl.usermodel.Placeholder;
import org.apache.poi.sl.usermodel.Sheet;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.poi.util.NotImplemented;
import org.apache.poi.util.Units;
import org.apache.poi.util.XMLHelper;
import org.apache.poi.xddf.usermodel.chart.XDDFChart;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlObject;
import org.apache.xmlbeans.XmlOptions;
import org.apache.xmlbeans.impl.values.XmlAnyTypeImpl;
import org.openxmlformats.schemas.drawingml.x2006.main.CTBlip;
import org.openxmlformats.schemas.drawingml.x2006.main.CTColorMapping;
import org.openxmlformats.schemas.drawingml.x2006.main.CTColorMappingOverride;
import org.openxmlformats.schemas.drawingml.x2006.main.CTHyperlink;
import org.openxmlformats.schemas.drawingml.x2006.main.STColorSchemeIndex;
import org.openxmlformats.schemas.presentationml.x2006.main.CTConnector;
import org.openxmlformats.schemas.presentationml.x2006.main.CTGraphicalObjectFrame;
import org.openxmlformats.schemas.presentationml.x2006.main.CTGroupShape;
import org.openxmlformats.schemas.presentationml.x2006.main.CTOleObject;
import org.openxmlformats.schemas.presentationml.x2006.main.CTPicture;
import org.openxmlformats.schemas.presentationml.x2006.main.CTPlaceholder;
import org.openxmlformats.schemas.presentationml.x2006.main.CTShape;
import org.w3c.dom.Node;

@Beta
public abstract class XSLFSheet extends POIXMLDocumentPart
        implements XSLFShapeContainer, Sheet<XSLFShape,XSLFTextParagraph> {
    private static final int MAX_NODE_DEPTH = 1000;
    private static final String DML_NS = "http://schemas.openxmlformats.org/drawingml/2006/main";
    private static final String PML_NS = "http://schemas.openxmlformats.org/presentationml/2006/main";
    private static final String MC_NS = "http://schemas.openxmlformats.org/markup-compatibility/2006";
    private static final QName GRAPHIC_FRAME = new QName(PML_NS, "graphicFrame");
    private static final QName MC_CHOICE = new QName(MC_NS, "Choice");
    private static final QName MC_ALTERNATE_CONTENT = new QName(MC_NS, "AlternateContent");
    private static final QName HYPERLINK_REL_ID =
            new QName("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id");
    private static final Set<String> HYPERLINK_ELEMENTS =
            Set.of("hlinkClick", "hlinkHover", "hlinkMouseOver");
    private static final Logger LOG = PoiLogManager.getLogger(XSLFSheet.class);
    private static final String RELATIONSHIPS_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String STRICT_RELATIONSHIPS_NS = "http://purl.oclc.org/ooxml/officeDocument/relationships";

    /**
     * The types of the relationships a graphic frame can use, i.e. the ones which may be removed
     * together with the frame. A sheet has relationships which no attribute of its xml refers to,
     * e.g. to its notes, layout or comments, and these must never be taken for unused.
     */
    private static final Set<String> GRAPHIC_FRAME_RELATION_TYPES = Set.of(
        XSLFRelation.CHART.getRelation(),
        POIXMLDocument.OLE_OBJECT_REL_TYPE,
        POIXMLDocument.PACK_OBJECT_REL_TYPE,
        XSLFRelation.IMAGES.getRelation(),
        XSLFRelation.HDPHOTO_WDP.getRelation(),
        XSLFRelation.HYPERLINK.getRelation(),
        XSLFRelation.SLIDE.getRelation(),
        RELATIONSHIPS_NS + "/diagramData",
        RELATIONSHIPS_NS + "/diagramLayout",
        RELATIONSHIPS_NS + "/diagramQuickStyle",
        RELATIONSHIPS_NS + "/diagramColors",
        XSLFRelation.DIAGRAM_DRAWING.getRelation()
    );

    private XSLFDrawing _drawing;
    private List<XSLFShape> _shapes;
    private CTGroupShape _spTree;
    private XSLFTheme _theme;

    private List<XSLFTextShape>_placeholders;
    private Map<Long, XSLFSimpleShape> _placeholderByIdMap;
    private Map<Integer, XSLFSimpleShape> _placeholderByTypeMap;

    private final SparseBitSet shapeIds = new SparseBitSet();

    protected XSLFSheet() {
        super();
    }

    /**
     * @since 3.14-Beta1
     */
    protected XSLFSheet(PackagePart part) {
        super(part);
    }

    /**
     * @return the XMLSlideShow this sheet belongs to
     */
    @Override
    public XMLSlideShow getSlideShow() {
        POIXMLDocumentPart p = getParent();
        while(p != null) {
            if(p instanceof XMLSlideShow slideShow){
                return slideShow;
            }
            p = p.getParent();
        }
        throw new IllegalStateException("SlideShow was not found");
    }

    /**
     * Checks that the XML of a sheet isn't nested more deeply than the classes for sheets and
     * shapes support: the shapes of a group, for one, are read with a call per level.
     *
     * @param xml the root of the XML of the sheet
     * @throws IOException if the XML is nested too deeply
     */
    static void checkNodeDepth(XmlObject xml) throws IOException {
        checkNodeDepth(xml.getDomNode());
    }

    /**
     * @param xml the root of the XML of the sheet
     * @throws IOException if the XML is nested too deeply
     * @see #checkNodeDepth(XmlObject)
     */
    static void checkNodeDepth(Node xml) throws IOException {
        if (xml == null) {
            return;
        }
        try {
            XMLHelper.getDepthOfChildNodes(xml, MAX_NODE_DEPTH);
        } catch (POIException e) {
            throw new IOException(e);
        }
    }

    @SuppressWarnings("WeakerAccess")
    protected int allocateShapeId() {
        final int nextId = shapeIds.nextClearBit(1);
        shapeIds.set(nextId);
        return nextId;
    }

    /**
     * @return whether a shape id is one that the ids in use are kept for: not the highest
     *      {@code int}, which the set of ids doesn't take and which is never the next free one
     */
    private static boolean isShapeIdToKeep(final int shapeId) {
        return shapeId >= 0 && shapeId < Integer.MAX_VALUE;
    }

    @SuppressWarnings("WeakerAccess")
    protected void registerShapeId(final int shapeId) {
        if (!isShapeIdToKeep(shapeId)) {
            return;
        }
        if (shapeIds.get(shapeId)) {
            LOG.atWarn().log("shape id {} has been already used.", box(shapeId));
        }
        shapeIds.set(shapeId);
    }

    @SuppressWarnings("WeakerAccess")
    protected void deregisterShapeId(final int shapeId) {
        if (!isShapeIdToKeep(shapeId)) {
            return;
        }
        if (!shapeIds.get(shapeId)) {
            LOG.atWarn().log("shape id {} hasn't been registered.", box(shapeId));
        }
        shapeIds.clear(shapeId);
    }

    @SuppressWarnings("WeakerAccess")
    protected static List<XSLFShape> buildShapes(CTGroupShape spTree, XSLFShapeContainer parent){
        final XSLFSheet sheet = (parent instanceof XSLFSheet s) ? s : ((XSLFShape)parent).getSheet();

        List<XSLFShape> shapes = new ArrayList<>();
        try (XmlCursor cur = spTree.newCursor()) {
            for (boolean b = cur.toFirstChild(); b; b = cur.toNextSibling()) {
                XmlObject ch = cur.getObject();
                if(ch instanceof CTShape sp){
                    // simple shape
                    XSLFAutoShape shape = XSLFAutoShape.create(sp, sheet);
                    shapes.add(shape);
                } else if (ch instanceof CTGroupShape grpSp){
                    shapes.add(new XSLFGroupShape(grpSp, sheet));
                } else if (ch instanceof CTConnector cxnSp){
                    shapes.add(new XSLFConnectorShape(cxnSp, sheet));
                } else if (ch instanceof CTPicture pic){
                    shapes.add(new XSLFPictureShape(pic, sheet));
                } else if (ch instanceof CTGraphicalObjectFrame frame){
                    XSLFGraphicFrame shape = XSLFGraphicFrame.create(frame, sheet);
                    shapes.add(shape);
                } else if (ch instanceof XmlAnyTypeImpl) {
                    // TODO: the link of the XLSF classes to the xml beans objects will
                    // be broken, when the elements are parsed a second time.
                    // Unfortunately, the xml schema type can't be set of the alternate
                    // content element
                    cur.push();
                    if (cur.toChild(PackageNamespaces.MARKUP_COMPATIBILITY, "Choice") && cur.toFirstChild()) {
                        try {
                            CTGroupShape grp = CTGroupShape.Factory.parse(cur.newXMLStreamReader());
                            shapes.addAll(buildShapes(grp, parent));
                        } catch (XmlException e) {
                            LOG.atDebug().withThrowable(e).log("unparsable alternate content");
                        }
                    }
                    cur.pop();
                }
            }
        }

        for (final XSLFShape s : shapes) {
            s.setParent(parent);
        }

        return shapes;
    }

    /**
     * @return top-level Xml bean representing this sheet
     */
    public abstract XmlObject getXmlObject();

    /**
     * Gets the tags part of the sheet itself, adding one if the sheet has none. The tags parts
     * of the shapes of the sheet are among {@link #getTagsParts()}.
     *
     * @return the tags part
     * @throws IllegalStateException if the sheet has no slide data to refer to the part from
     * @see XSLFTags#setTag(String, String)
     * @since 6.1.0
     */
    public XSLFTags createTags() {
        CTCommonSlideData cSld = null;
        XmlObject xml = getXmlObject();
        if (xml != null) {
            try (XmlCursor cursor = xml.newCursor()) {
                if (cursor.toChild(PML_NS, "cSld") && cursor.getObject() instanceof CTCommonSlideData data) {
                    cSld = data;
                }
            }
        }
        if (cSld == null) {
            throw new IllegalStateException("the sheet has no common slide data");
        }
        CTCustomerDataList custDataLst = cSld.isSetCustDataLst() ? cSld.getCustDataLst() : null;
        if (custDataLst != null && custDataLst.isSetTags()
                && getRelationById(custDataLst.getTags().getId()) instanceof XSLFTags tags) {
            return tags;
        }
        RelationPart rp = createRelationship(XSLFRelation.TAGS, XSLFFactory.getInstance(),
                getSlideShow().findNextAvailableFileNameIndex(XSLFRelation.TAGS), false);
        if (custDataLst == null) {
            custDataLst = cSld.addNewCustDataLst();
        }
        (custDataLst.isSetTags() ? custDataLst.getTags() : custDataLst.addNewTags())
                .setId(rp.getRelationship().getId());
        return rp.getDocumentPart();
    }

    /**
     * Gives this sheet a relationship to the slide that a link of copied content is to.
     * If the slide is of another presentation, the link is to the copy of that slide in this
     * presentation. If the slide was not copied yet, the relationship is one of this sheet to
     * itself for now: it becomes one to the copy when the slide is copied, and the link is
     * dropped if it was not by the time that this sheet is saved.
     *
     * @param target the slide that the link of the source sheet is to
     * @return the id of the relationship of this sheet
     */
    String importSlideLink(XSLFSlide target) {
        XMLSlideShow ppt = getSlideShow();
        XSLFSlide slide = target.getSlideShow() == ppt ? target : ppt.getImportedSlide(target);
        if (slide != null) {
            return addRelation(null, XSLFRelation.SLIDE, slide).getRelationship().getId();
        }
        // a relationship of its own, and not to a part with the name that the slide has in its presentation
        String relId = getPackagePart().addRelationship(getPackagePart().getPartName(), TargetMode.INTERNAL,
                XSLFRelation.SLIDE.getRelation()).getId();
        ppt.addPendingSlideLink(target, this, relId);
        return relId;
    }

    /**
     * @return whether the relationship is one that {@link #importSlideLink(XSLFSlide)} made
     *         for a slide that was not copied yet
     */
    private boolean isPendingSlideLink(String relId) {
        PackagePart part = getPackagePart();
        PackageRelationship rel = part.getRelationship(relId);
        return rel != null && rel.getTargetMode() == TargetMode.INTERNAL
                && XSLFRelation.SLIDE.getRelation().equals(rel.getRelationshipType())
                && part.getPartName().getName().equals(rel.getTargetURI().getPath())
                && getRelationById(relId) == null;
    }

    /**
     * Makes a link that {@link #importSlideLink(XSLFSlide)} left open a link to the copy of
     * the slide it is to
     *
     * @param relId the id of the relationship of this sheet to itself
     * @param target the copy of the slide
     */
    void resolveSlideLink(String relId, XSLFSlide target) {
        if (!isPendingSlideLink(relId)) {
            // the content with the link is gone
            return;
        }
        PackagePart part = getPackagePart();
        part.removeRelationship(relId);
        PackageRelationship existing = part.findExistingRelation(target.getPackagePart());
        if (existing == null) {
            addRelation(relId, XSLFRelation.SLIDE, target);
            return;
        }
        if (getRelationById(existing.getId()) == null) {
            addRelation(existing.getId(), XSLFRelation.SLIDE, target);
        }
        String newId = existing.getId();
        forEachHyperlink(relId, cursor -> cursor.setAttributeText(HYPERLINK_REL_ID, newId));
    }

    /**
     * Drops the links to slides of another presentation that were not copied to this one
     */
    private void removePendingSlideLinks() {
        XMLSlideShow ppt = getSlideShow();
        if (ppt == null) {
            return;
        }
        for (String relId : ppt.removePendingSlideLinks(this)) {
            if (!isPendingSlideLink(relId)) {
                continue;
            }
            LOG.atWarn().log("dropping a hyperlink to a slide of another slideshow, as the slide was not imported");
            forEachHyperlink(relId, cursor -> {
                cursor.setAttributeText(HYPERLINK_REL_ID, "");
                cursor.removeAttribute(new QName("action"));
            });
            getPackagePart().removeRelationship(relId);
        }
    }

    /**
     * @param relId the id of a relationship
     * @param action what to do with a cursor at each hyperlink element of this sheet that
     *        uses the relationship
     */
    private void forEachHyperlink(String relId, java.util.function.Consumer<XmlCursor> action) {
        XmlObject xml = getXmlObject();
        if (xml == null) {
            return;
        }
        try (XmlCursor cursor = xml.newCursor()) {
            for (boolean more = cursor.toFirstChild(); more; more = toNextStart(cursor)) {
                QName name = cursor.getName();
                if (name != null && DML_NS.equals(name.getNamespaceURI())
                        && HYPERLINK_ELEMENTS.contains(name.getLocalPart())
                        && relId.equals(cursor.getAttributeText(HYPERLINK_REL_ID))) {
                    action.accept(cursor);
                }
            }
        }
    }

    /**
     * Removes the links of this sheet to another sheet, as when that sheet is removed from
     * the presentation: the relationships to it, and the hyperlink elements that use them
     * ({@code a:hlinkClick}, {@code a:hlinkHover} and {@code a:hlinkMouseOver}). The text and
     * the shapes that had the links stay.
     *
     * @param target the sheet that is linked to
     */
    void removeLinksTo(XSLFSheet target) {
        List<String> relIds = new ArrayList<>();
        for (RelationPart rp : getRelationParts()) {
            if (rp.getDocumentPart() == target) {
                relIds.add(rp.getRelationship().getId());
            }
        }
        if (relIds.isEmpty()) {
            return;
        }
        XmlObject xml = getXmlObject();
        if (xml != null) {
            try (XmlCursor cursor = xml.newCursor()) {
                // the cursor is at the start of the sheet: go through the elements below it
                cursor.push();
                boolean more = cursor.toFirstChild();
                while (more) {
                    QName name = cursor.getName();
                    if (name != null && DML_NS.equals(name.getNamespaceURI())
                            && HYPERLINK_ELEMENTS.contains(name.getLocalPart())
                            && relIds.contains(cursor.getAttributeText(HYPERLINK_REL_ID))) {
                        // removing the element leaves the cursor on what followed it
                        cursor.removeXml();
                        more = cursor.isStart() || toNextStart(cursor);
                    } else {
                        more = toNextStart(cursor);
                    }
                }
                cursor.pop();
            }
        }
        for (String relId : relIds) {
            removeRelation(relId);
        }
    }

    /**
     * Removes the zooms of this sheet to a slide or a section. A zoom is a graphic frame,
     * usually in an {@code mc:AlternateContent} that also has a picture to show in its place,
     * which goes with it. A summary zoom has an object for each of its sections: only the
     * object is removed, unless it is the last.
     *
     * @param namespace the namespace of the kind of zoom
     * @param objectName the name of the element that refers to what is zoomed to
     * @param attribute the name of its attribute with the id of the slide or the section
     * @param value the id
     * @return whether a zoom was removed
     */
    boolean removeZooms(String namespace, String objectName, String attribute, String value) {
        XmlObject xml = getXmlObject();
        if (xml == null) {
            return false;
        }
        QName object = new QName(namespace, objectName);
        QName id = new QName(attribute);
        boolean removed = false;
        while (removeZoom(xml, object, id, value)) {
            removed = true;
        }
        if (removed) {
            // the shapes are read again from what is left
            _shapes = null;
            _drawing = null;
            _placeholders = null;
        }
        return removed;
    }

    private static boolean removeZoom(XmlObject xml, QName object, QName id, String value) {
        try (XmlCursor cursor = xml.newCursor()) {
            boolean more = cursor.toFirstChild();
            while (more && !(object.equals(cursor.getName())
                    && value.equalsIgnoreCase(cursor.getAttributeText(id)))) {
                more = toNextStart(cursor);
            }
            if (!more) {
                return false;
            }
            try (XmlCursor up = cursor.newCursor()) {
                // another object of the same zoom
                boolean others = up.toParent() && up.toChild(object, 1);
                up.toCursor(cursor);
                while (!others && up.toParent()) {
                    if (GRAPHIC_FRAME.equals(up.getName())) {
                        try (XmlCursor outer = up.newCursor()) {
                            if (outer.toParent() && MC_CHOICE.equals(outer.getName())
                                    && outer.toParent() && MC_ALTERNATE_CONTENT.equals(outer.getName())) {
                                outer.removeXml();
                            } else {
                                up.removeXml();
                            }
                        }
                        return true;
                    }
                }
            }
            cursor.removeXml();
            return true;
        }
    }

    /**
     * Moves a cursor to the start of the next element in document order
     *
     * @return {@code false} if there is none, the cursor is then at the end of the document
     */
    private static boolean toNextStart(XmlCursor cursor) {
        while (cursor.hasNextToken()) {
            if (cursor.toNextToken().isStart()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Gets the tags parts of the sheet and of its shapes: the data add-ins and other programs
     * have attached to them. The tags of the presentation itself are in
     * {@link XMLSlideShow#getTagsParts()}.
     *
     * @return the tags parts, not modifiable, empty if the sheet has none
     * @since 6.1.0
     */
    public List<XSLFTags> getTagsParts() {
        List<XSLFTags> parts = new ArrayList<>();
        for (POIXMLDocumentPart p : getRelations()) {
            if (p instanceof XSLFTags tags) {
                parts.add(tags);
            }
        }
        return Collections.unmodifiableList(parts);
    }

    private XSLFDrawing getDrawing(){
        initDrawingAndShapes();
        return _drawing;
    }

    /**
     * Returns an array containing all of the shapes in this sheet
     *
     * @return a list of all shapes in this sheet
     */
    @Override
    public List<XSLFShape> getShapes(){
        initDrawingAndShapes();
        return _shapes;
    }

    /**
     * Helper method for initializing drawing and shapes in one go.
     * If they are initialized separately, there's a risk that shapes
     * get added twice, e.g. a shape is added to the drawing, then
     * buildShapes is called and at last the shape is added to shape list
     */
    private void initDrawingAndShapes() {
        CTGroupShape cgs = getSpTree();
        if(_drawing == null) {
            _drawing = new XSLFDrawing(this, cgs);
        }
        if (_shapes == null) {
            _shapes = buildShapes(cgs, this);
        }
    }

    // shape factory methods

    @Override
    public XSLFAutoShape createAutoShape(){
        XSLFAutoShape sh = getDrawing().createAutoShape();
        getShapes().add(sh);
        sh.setParent(this);
        return sh;
    }

    @Override
    public XSLFFreeformShape createFreeform(){
        XSLFFreeformShape sh = getDrawing().createFreeform();
        getShapes().add(sh);
        sh.setParent(this);
        return sh;
    }

    @Override
    public XSLFTextBox createTextBox(){
        XSLFTextBox sh = getDrawing().createTextBox();
        getShapes().add(sh);
        sh.setParent(this);
        return sh;
    }

    @Override
    public XSLFConnectorShape createConnector(){
        XSLFConnectorShape sh = getDrawing().createConnector();
        getShapes().add(sh);
        sh.setParent(this);
        return sh;
    }

    @Override
    public XSLFGroupShape createGroup(){
        XSLFGroupShape sh = getDrawing().createGroup();
        getShapes().add(sh);
        sh.setParent(this);
        return sh;
    }

    @Override
    public XSLFPictureShape createPicture(PictureData pictureData){
        if (!(pictureData instanceof XSLFPictureData xPictureData)) {
            throw new IllegalArgumentException("pictureData needs to be of type XSLFPictureData");
        }

        RelationPart rp = addRelation(null, XSLFRelation.IMAGES, xPictureData);

        XSLFPictureShape sh = getDrawing().createPicture(rp.getRelationship().getId());
        new DrawPictureShape(sh).resize();
        getShapes().add(sh);
        sh.setParent(this);
        return sh;
    }

    public XSLFTable createTable(){
        XSLFTable sh = getDrawing().createTable();
        getShapes().add(sh);
        sh.setParent(this);
        return sh;
    }

    @Override
    public XSLFTable createTable(int numRows, int numCols){
        if (numRows < 1 || numCols < 1) {
            throw new IllegalArgumentException("numRows and numCols must be greater than 0");
        }
        XSLFTable sh = getDrawing().createTable();
        getShapes().add(sh);
        sh.setParent(this);
        for (int r=0; r<numRows; r++) {
            XSLFTableRow row = sh.addRow();
            for (int c=0; c<numCols; c++) {
                row.addCell();
            }
        }
        return sh;
    }


    @Override
    public XSLFObjectShape createOleShape(PictureData pictureData) {
        if (!(pictureData instanceof XSLFPictureData xPictureData)) {
            throw new IllegalArgumentException("pictureData needs to be of type XSLFPictureData");
        }
        RelationPart rp = addRelation(null, XSLFRelation.IMAGES, xPictureData);

        XSLFObjectShape sh = getDrawing().createOleShape(rp.getRelationship().getId());
        CTOleObject oleObj = sh.getCTOleObject();
        Dimension dim = pictureData.getImageDimension();
        oleObj.setImgW(Units.toEMU(dim.getWidth()));
        oleObj.setImgH(Units.toEMU(dim.getHeight()));

        getShapes().add(sh);
        sh.setParent(this);
        return sh;
    }

    /**
     * Returns an iterator over the shapes in this sheet
     *
     * @return an iterator over the shapes in this sheet
     */
    @Override
    public Iterator<XSLFShape> iterator(){
        return getShapes().iterator();
    }

    /**
     * This method is not yet supported.
     *
     * @throws UnsupportedOperationException this method is not yet supported
     */
    @NotImplemented
    @Override
    public void addShape(XSLFShape shape) {
        throw new UnsupportedOperationException(
                "Adding a shape from a different container is not supported -"
                        + " create it from scratch with the XSLFSheet.create* methods");
    }

    /**
     * Removes the specified shape from this sheet, if it is present
     * (optional operation).  If this sheet does not contain the element,
     * it is unchanged.
     *
     * @param xShape shape to be removed from this sheet, if present
     * @return {@code true} if this sheet contained the specified element
     * @throws IllegalArgumentException if the type of the specified shape
     *         is incompatible with this sheet (optional)
     */
    /**
     * Removes {@code obj} via {@code remover}, looking up its index in {@code elements}.
     * This avoids {@code List.remove(Object)} on an xmlbeans list, which looks up each element by index.
     */
    /**
     * @return true, if {@code obj} was one of the elements and has been removed
     */
    static boolean removeElement(XmlObject[] elements, XmlObject obj, IntConsumer remover) {
        for (int i = 0; i < elements.length; i++) {
            if (elements[i] == obj) {
                remover.accept(i);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean removeShape(XSLFShape xShape) {
        XmlObject obj = xShape.getXmlObject();
        CTGroupShape spTree = getSpTree();
        deregisterShapeId(xShape.getShapeId());
        if(obj instanceof CTShape){
            removeElement(spTree.getSpArray(), obj, spTree::removeSp);
        } else if (obj instanceof CTGroupShape) {
            XSLFGroupShape gs = (XSLFGroupShape)xShape;
            new ArrayList<>(gs.getShapes()).forEach(gs::removeShape);
            removeElement(spTree.getGrpSpArray(), obj, spTree::removeGrpSp);
        } else if (obj instanceof CTConnector) {
            removeElement(spTree.getCxnSpArray(), obj, spTree::removeCxnSp);
        } else if (obj instanceof CTGraphicalObjectFrame) {
            Set<String> relIds = getRelationIds(obj);
            // the relationship ids of a frame of another sheet are not the ones of this sheet
            if (removeElement(spTree.getGraphicFrameArray(), obj, spTree::removeGraphicFrame)) {
                removeUnusedRelations((XSLFGraphicFrame)xShape, relIds);
            }
        } else if (obj instanceof CTPicture) {
            XSLFPictureShape ps = (XSLFPictureShape)xShape;
            removePictureRelation(ps);
            removeElement(spTree.getPicArray(), obj, spTree::removePic);
        } else {
            throw new IllegalArgumentException("Unsupported shape: " + xShape);
        }
        return getShapes().remove(xShape);
    }

    /**
     * Removes all of the elements from this container (optional operation).
     * The container will be empty after this call returns.
     */
    @Override
    public void clear() {
        List<XSLFShape> shapes = new ArrayList<>(getShapes());
        for(XSLFShape shape : shapes){
            removeShape(shape);
        }
    }

    protected abstract String getRootElementName();

    @SuppressWarnings("WeakerAccess")
    protected CTGroupShape getSpTree(){
        if(_spTree == null) {
            XmlObject root = getXmlObject();
            XmlObject[] sp = root.selectPath(
                    "declare namespace p='" + NS_PRESENTATIONML + "' .//*/p:spTree");
            if(sp.length == 0) {
                throw new IllegalStateException("CTGroupShape was not found");
            }
            XmlObject xmlObject = sp[0];
            if (!(xmlObject instanceof CTGroupShape groupShape)) {
                throw new IllegalArgumentException("Had unexpected type of entry: " + xmlObject.getClass());
            }
            _spTree = groupShape;
        }
        return _spTree;
    }

    @Override
    protected final void commit() throws IOException {
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        String docName = getRootElementName();
        if(docName != null) {
            xmlOptions.setSaveSyntheticDocumentElement(new QName(NS_PRESENTATIONML, docName));
        }

        removeLinksToMissingSlides();
        removePendingSlideLinks();

        PackagePart part = getPackagePart();
        try (OutputStream out = part.getOutputStream()) {
            getXmlObject().save(out, xmlOptions);
        }
    }

    /**
     * Drops the hyperlinks to slides which are not part of the package of this sheet, so no relationship
     * to a missing part is written. A link copied from another slideshow refers to its slide by part name
     * only, and that slide might never have been imported.
     */
    private void removeLinksToMissingSlides() {
        OPCPackage pkg = getPackagePart().getPackage();
        Map<String, POIXMLDocumentPart> missing = new HashMap<>();
        for (RelationPart rp : getRelationParts()) {
            POIXMLDocumentPart target = rp.getDocumentPart();
            if (target instanceof XSLFSlide && target.getPackagePart() != null
                    && XSLFRelation.SLIDE.getRelation().equals(rp.getRelationship().getRelationshipType())
                    && !pkg.containPart(target.getPackagePart().getPartName())) {
                missing.put(rp.getRelationship().getId(), target);
            }
        }
        if (missing.isEmpty()) {
            return;
        }

        for (String name : new String[]{"hlinkClick", "hlinkHover", "hlinkMouseOver"}) {
            String path = "declare namespace a='" + XSLFRelation.NS_DRAWINGML + "' .//a:" + name;
            for (XmlObject xo : getXmlObject().selectPath(path)) {
                if (xo instanceof CTHyperlink link && missing.containsKey(link.getId())) {
                    LOG.atWarn().log("dropping the hyperlink to {}, as the slide is not in this slideshow",
                        missing.get(link.getId()).getPackagePart().getPartName());
                    link.setId("");
                    if (link.isSetAction()) {
                        link.unsetAction();
                    }
                }
            }
        }
        // the slide belongs to another package (or was removed), so only the relation is removed
        for (POIXMLDocumentPart target : missing.values()) {
            removeRelation(target, false);
        }
    }

    /**
     * Set the contents of this sheet to be a copy of the source sheet.
     * This method erases any existing shapes and replaces them with
     * object from the source sheet.
     *
     * @param src the source sheet to copy data from
     * @return modified 'this'
     */
    public XSLFSheet importContent(XSLFSheet src){
        _spTree = null;

        // first copy the source xml
        getSpTree().set(src.getSpTree().copy());

        wipeAndReinitialize(src, 0, Collections.singletonList(getSpTree()));

        return this;
    }

    /**
     * @param copied what was copied from the source sheet: its shape tree, or some of its shapes
     */
    private void wipeAndReinitialize(XSLFSheet src, int offset, List<? extends XmlObject> copied) {
        // the copied xml has the relationship ids of the source sheet. What the shapes do not
        // import themselves is imported here: before the shapes are, as some of them read
        // the id to import from their copy
        XSLFRelationImporter importer = new XSLFRelationImporter(src, this);
        copied.forEach(importer::beforeShapes);

        // explicitly initialize drawing and shapes from _spTree
        _shapes = null;
        _drawing = null;
        initDrawingAndShapes();

        // placeholders will be implicitly initialized when requested
        _placeholders = null;

        // update each shape according to its own additional copy rules
        List<XSLFShape> tgtShapes = getShapes();
        List<XSLFShape> srcShapes = src.getShapes();
        for(int i = 0; i < srcShapes.size(); i++){
            XSLFShape s1 = srcShapes.get(i);
            XSLFShape s2 = tgtShapes.get(offset + i);

            s2.copy(s1);
        }

        // the shapes write their text again from the source
        copied.forEach(importer::afterShapes);
    }

    /**
     * Append content to this sheet.
     *
     * @param src the source sheet
     * @return modified {@code this}.
     */
    @SuppressWarnings("unused")
    public XSLFSheet appendContent(XSLFSheet src){
        int numShapes = getShapes().size();
        CTGroupShape spTree = getSpTree();
        CTGroupShape srcTree = src.getSpTree();

        List<XmlObject> copied = new ArrayList<>();
        for(XmlObject ch : srcTree.selectPath("*")){
            if(ch instanceof CTShape){ // simple shape
                copied.add(spTree.addNewSp().set(ch.copy()));
            } else if (ch instanceof CTGroupShape){
                copied.add(spTree.addNewGrpSp().set(ch.copy()));
            } else if (ch instanceof CTConnector){
                copied.add(spTree.addNewCxnSp().set(ch.copy()));
            } else if (ch instanceof CTPicture){
                copied.add(spTree.addNewPic().set(ch.copy()));
            } else if (ch instanceof CTGraphicalObjectFrame){
                copied.add(spTree.addNewGraphicFrame().set(ch.copy()));
            }
        }

        wipeAndReinitialize(src, numShapes, copied);

        return this;
    }

    /**
     * @return theme (shared styles) associated with this theme.
     *  By default returns {@code null} which means that this sheet is theme-less.
     *  Sheets that support the notion of themes (slides, masters, layouts, etc.) should override this
     *  method and return the corresponding package part.
     */
    public XSLFTheme getTheme() {
        if (_theme != null || !isSupportTheme()) {
            return _theme;
        }

        getRelations().stream()
                .filter(p -> p instanceof XSLFTheme)
                .findAny()
                .ifPresent(p -> _theme = (XSLFTheme)p);

        return _theme;
    }



    /**
     * @return {@code true} if this class supports themes
     */
    boolean isSupportTheme() {
        return false;
    }

    /**
     * @return the color mapping for this slide type
     */
    String mapSchemeColor(String schemeColor) {
        return null;
    }

    @SuppressWarnings("WeakerAccess")
    protected XSLFTextShape getTextShapeByType(Placeholder type){
        for(XSLFShape shape : this.getShapes()){
            if(shape instanceof XSLFTextShape txt) {
                if(txt.getTextType() == type) {
                    return txt;
                }
            }
        }
        return null;
    }

    @SuppressWarnings("WeakerAccess")
    public XSLFSimpleShape getPlaceholder(Placeholder ph) {
        return getPlaceholderByType(ph.ooxmlId);
    }

    @Internal
    public XSLFSimpleShape getPlaceholder(CTPlaceholder ph) {
        XSLFSimpleShape shape = null;
        if(ph.isSetIdx()) {
            shape = getPlaceholderById(ph.getIdx());
        }

        if (shape == null && ph.isSetType()) {
            shape = getPlaceholderByType(ph.getType().intValue());
        }
        return shape;
    }

    private void initPlaceholders() {
        if(_placeholders == null) {
            _placeholders = new ArrayList<>();
            _placeholderByIdMap = new HashMap<>();
            _placeholderByTypeMap = new HashMap<>();

            for(final XSLFShape sh : getShapes()){
                if(sh instanceof XSLFTextShape sShape){
                    final CTPlaceholder ph = sShape.getPlaceholderDetails().getCTPlaceholder(false);
                    if(ph != null) {
                        _placeholders.add(sShape);
                        if(ph.isSetIdx()) {
                            _placeholderByIdMap.put(ph.getIdx(), sShape);
                        }
                        if(ph.isSetType()){
                            int typeInt = ph.getType().intValue();
                            // Prefer the canonical (unindexed or idx=0) placeholder as the
                            // representative for its type. A placeholder with an explicit non-zero
                            // idx is a secondary variant (e.g. a second title box in a layout) and
                            // must not displace the canonical entry, otherwise type-based lookups
                            // will resolve to the wrong shape and inherit incorrect styles.
                            boolean isCanonical = !ph.isSetIdx() || ph.getIdx() == 0;
                            if (isCanonical || !_placeholderByTypeMap.containsKey(typeInt)) {
                                _placeholderByTypeMap.put(typeInt, sShape);
                            }
                        }
                    }
                }
            }
        }
    }

    private XSLFSimpleShape getPlaceholderById(long id) {
        initPlaceholders();
        return _placeholderByIdMap.get(id);
    }

    XSLFSimpleShape getPlaceholderByType(int ordinal) {
        initPlaceholders();
        return _placeholderByTypeMap.get(ordinal);
    }

    /**
     *
     * @param idx 0-based index of a placeholder in the sheet
     * @return placeholder
     */
    public XSLFTextShape getPlaceholder(int idx) {
        initPlaceholders();
        return _placeholders.get(idx);
    }

    /**
     *
     * @return all placeholder shapes in this sheet
     */
    @SuppressWarnings("WeakerAccess")
    public XSLFTextShape[] getPlaceholders() {
        initPlaceholders();
        return _placeholders.toArray(new XSLFTextShape[0]);
    }

    /**
     *
     * @return whether shapes on the master sheet should be shown. By default master graphics is turned off.
     * Sheets that support the notion of master (slide, slideLayout) should override it and
     * check this setting in the sheet XML
     */
    @Override
    public boolean getFollowMasterGraphics(){
        return false;
    }

    /**
     * @return  background for this sheet
     */
    @Override
    public XSLFBackground getBackground() {
        return null;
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

    /**
     * Import a picture data from another document.
     *
     * @param blipId        ID of the package relationship to retrieve.
     * @param parent        parent document containing the data to import
     * @return ID of the created relationship, empty if the parent does not have the
     *         relationship: the picture is then one that cannot be shown, as it was
     */
    String importBlip(String blipId, POIXMLDocumentPart parent) {
        if (blipId == null || blipId.isEmpty() || parent.getRelationPartById(blipId) == null) {
            // an id that is left could be the id of something else in this sheet
            LOG.atWarn().log("the picture {} of copied content is not there, it is dropped", blipId);
            return "";
        }
        return getSlideShow().importBlip(blipId, parent, this);
    }

    /**
     * Helper method for sheet and group shapes
     *
     * @param pictureShape the picture shapes whose relation is to be removed,
     *                     only if there are no more relations on its sheet to that picture
     */
    void removePictureRelation(XSLFPictureShape pictureShape) {
        int numberOfRelations = 0;
        String targetBlipId = pictureShape.getBlipId();
        for (XSLFShape shape : pictureShape.getSheet().getShapes()) {
            if (shape instanceof XSLFPictureShape currentPictureShape) {
                String currentBlipId = currentPictureShape.getBlipId();
                if (currentBlipId != null && currentBlipId.equals(targetBlipId)) {
                    numberOfRelations++;
                }
            }
        }
        if (numberOfRelations <= 1) {
            removeRelation(pictureShape.getBlipId());
        }
        removeBlipExtensionRelations(pictureShape, targetBlipId);
    }

    /**
     * Removes the relations to the images which the extensions of the blip of a picture refer to,
     * e.g. its SVG image, only if nothing else on this sheet refers to them.
     *
     * @param pictureShape the picture shape, which is about to be removed and is still part of the sheet xml
     * @param blipId the id of the main image of the picture, whose relation is handled by the caller
     */
    private void removeBlipExtensionRelations(XSLFPictureShape pictureShape, String blipId) {
        CTBlip blip = pictureShape.getBlip();
        // the relationship ids of a picture of another sheet are not the ones of this sheet
        if (pictureShape.getSheet() != this || blip == null || !blip.isSetExtLst()) {
            return;
        }
        Map<String, Integer> extRefs = countRelationIds(blip.getExtLst());
        if (extRefs.isEmpty()) {
            return;
        }
        Map<String, Integer> sheetRefs = countRelationIds(getXmlObject());
        PackagePart sheetPart = getPackagePart();
        for (Map.Entry<String, Integer> ref : extRefs.entrySet()) {
            String relId = ref.getKey();
            if (relId.equals(blipId) || !ref.getValue().equals(sheetRefs.get(relId))) {
                // the main image, or something else on the sheet uses the relation as well
                continue;
            }
            PackageRelationship rel = sheetPart.hasRelationships() ? sheetPart.getRelationship(relId) : null;
            if (rel != null && XSLFRelation.IMAGES.getRelation().equals(rel.getRelationshipType())
                    && getRelationById(relId) instanceof XSLFPictureData) {
                removeRelation(relId);
            }
        }
    }

    /**
     * Helper method for sheet and group shapes
     *
     * @param xml the xml of a shape, which is about to be removed
     * @return the ids of the relationships of this sheet, which the shape uses
     */
    static Set<String> getRelationIds(XmlObject xml) {
        return new HashSet<>(countRelationIds(xml).keySet());
    }

    /**
     * @return the ids of the relationships, which the xml refers to, with the number of references
     */
    private static Map<String, Integer> countRelationIds(XmlObject xml) {
        Map<String, Integer> ids = new HashMap<>();
        try (XmlCursor cur = xml.newCursor(); XmlCursor end = xml.newCursor()) {
            end.toEndToken();
            while (cur.toNextToken() != XmlCursor.TokenType.NONE && cur.isLeftOf(end)) {
                if (cur.isAttr() && isRelationshipsNamespace(cur.getName().getNamespaceURI())) {
                    // an action hyperlink, e.g. to the next slide, has an empty id and no relationship
                    String id = cur.getTextValue();
                    if (id != null && !id.isEmpty()) {
                        ids.merge(id, 1, Integer::sum);
                    }
                }
            }
        }
        return ids;
    }

    private static boolean isRelationshipsNamespace(String namespaceURI) {
        return RELATIONSHIPS_NS.equals(namespaceURI) || STRICT_RELATIONSHIPS_NS.equals(namespaceURI);
    }

    /**
     * Helper method for sheet and group shapes
     *
     * @param frame  the removed graphic frame of a chart, an embedded object, a diagram, ...
     * @param relIds the relationship ids the frame used, collected before it was removed
     */
    void removeUnusedRelations(XSLFGraphicFrame frame, Set<String> relIds) {
        removeUnusedRelations(relIds);
        if (frame instanceof XSLFDiagram diagram) {
            // the diagram drawing is referred to by the diagram data and not by the frame,
            // so it is released together with the relation to the data
            XSLFDiagramDrawing drawing = diagram.getDiagramDrawing();
            if (drawing != null && getRelationById(diagram.getDataModelId()) == null) {
                removeRelation(drawing);
            }
        }
    }

    /**
     * Helper method for sheet and group shapes
     *
     * @param relIds the relationship ids of a removed shape, whose relations are to be removed,
     *               only if nothing else on this sheet refers to them
     */
    void removeUnusedRelations(Set<String> relIds) {
        if (relIds.isEmpty()) {
            // e.g. a table without hyperlinks, no need to scan the sheet
            return;
        }
        relIds.removeAll(getRelationIds(getXmlObject()));
        PackagePart sheetPart = getPackagePart();
        for (String relId : relIds) {
            PackageRelationship rel = sheetPart.hasRelationships() ? sheetPart.getRelationship(relId) : null;
            if (rel == null || !GRAPHIC_FRAME_RELATION_TYPES.contains(rel.getRelationshipType())) {
                // e.g. the id of a frame copied from another sheet, which is the id of the notes here
                continue;
            }
            POIXMLDocumentPart part = getRelationById(relId);
            if (part == null) {
                // not a relation to a part of the package, e.g. the url of a hyperlink in a table cell
                removeExternalRelationship(rel);
                continue;
            }
            removeRelation(relId);
            if (part instanceof XSLFChart chart
                    && !getPackagePart().getPackage().containPart(part.getPackagePart().getPartName())) {
                getSlideShow().onChartRemoved(chart);
            }
        }
    }

    private void removeExternalRelationship(PackageRelationship rel) {
        if (!removeReferenceRelationship(rel.getId()) && rel.getTargetMode() == TargetMode.EXTERNAL) {
            getPackagePart().removeRelationship(rel.getId());
        }
    }


    @Override
    public XSLFPlaceholderDetails getPlaceholderDetails(Placeholder placeholder) {
        final XSLFSimpleShape ph = getPlaceholder(placeholder);
        return (ph == null) ? null : new XSLFPlaceholderDetails(ph);
    }

    /**
     * this method will add chart into slide
     * with default height, width, x and y
     * @param chart xslf chart object
     * @since 4.1.0
     */
    public void addChart(XSLFChart chart) {
        Rectangle2D rect2D = new Rectangle(XDDFChart.DEFAULT_X, XDDFChart.DEFAULT_Y,
                XDDFChart.DEFAULT_WIDTH, XDDFChart.DEFAULT_HEIGHT);

        this.addChart(chart, rect2D);
    }

    /**
     * this method will add chart into slide
     * with given height, width, x and y
     * @param chart xslf chart object
     * @since 4.1.0
     */
    public void addChart(XSLFChart chart, Rectangle2D rect2D) {
        RelationPart rp = addRelation(null, XSLFRelation.CHART, chart);
        getDrawing().addChart(rp.getRelationship().getId(), rect2D);
    }

    protected String mapSchemeColor(CTColorMappingOverride cmapOver, String schemeColor) {
        String slideColor = mapSchemeColor((cmapOver == null) ? null : cmapOver.getOverrideClrMapping(), schemeColor);
        if (slideColor != null) {
            return slideColor;
        }
        XSLFSheet master = (XSLFSheet)getMasterSheet();
        String masterColor = (master == null) ? null : master.mapSchemeColor(schemeColor);
        return (masterColor == null) ? schemeColor : masterColor;
    }

    protected String mapSchemeColor(CTColorMapping cmap, String schemeColor) {
        STColorSchemeIndex.Enum schemeMap = null;
        if (cmap != null && schemeColor != null) {
            schemeMap = switch (schemeColor) {
                case "accent1" -> cmap.getAccent1();
                case "accent2" -> cmap.getAccent2();
                case "accent3" -> cmap.getAccent3();
                case "accent4" -> cmap.getAccent4();
                case "accent5" -> cmap.getAccent5();
                case "accent6" -> cmap.getAccent6();
                case "bg1" -> cmap.getBg1();
                case "bg2" -> cmap.getBg2();
                case "folHlink" -> cmap.getFolHlink();
                case "hlink" -> cmap.getHlink();
                case "tx1" -> cmap.getTx1();
                case "tx2" -> cmap.getTx2();
                default -> null;
            };
        }
        return (schemeMap == null) ? null : schemeMap.toString();
    }
}
