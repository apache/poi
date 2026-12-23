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

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.namespace.QName;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageNamespaces;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagePartName;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.Internal;
import org.apache.poi.xssf.usermodel.XSSFRelation;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlObject;

/**
 * Points xml that was copied from one sheet to another to relationships of the sheet it was
 * copied to: the copied xml still has the relationship ids of the source sheet, which mean
 * nothing, or something else, in the other sheet.
 * <p>
 * The shapes of a sheet do this themselves for their pictures, links and charts, see
 * {@link XSLFShape#copy(XSLFShape)}. This class does it for everything else: OLE objects,
 * video and audio, diagrams, linked pictures, and what is inside elements that are not
 * shapes of the sheet, such as tables and {@code mc:AlternateContent}. The parts that are
 * not pictures are copied as they are, with the parts they refer to.
 */
@Internal
final class XSLFRelationImporter {
    private static final Logger LOG = PoiLogManager.getLogger(XSLFRelationImporter.class);

    private static final String REL_NS = PackageRelationshipTypes.CORE_PROPERTIES_ECMA376_NS;
    private static final String P_NS = XSSFRelation.NS_PRESENTATIONML;
    private static final String A_NS = XSSFRelation.NS_DRAWINGML;
    private static final String CHART_NS = XSSFRelation.NS_CHART;
    private static final String DIAGRAM_NS = "http://schemas.openxmlformats.org/drawingml/2006/diagram";
    private static final String DIAGRAM_DRAWING_NS = "http://schemas.microsoft.com/office/drawing/2008/diagram";
    private static final String DIAGRAM_DATA_REL = "/diagramData";
    private static final Pattern NUMBERED_NAME = Pattern.compile("^(.*?)(\\d*)(\\.[^./]*)?$");

    /** what of the copied xml is to be handled */
    private enum Pass {
        /** all but the text of the shapes of the sheet, which the shapes write again from the source */
        BEFORE_SHAPES,
        /** the text of the shapes of the sheet */
        TEXT_OF_SHAPES,
        /** all of it: the xml is not of shapes */
        ALL
    }

    private final XSLFSheet src;
    private final XSLFSheet dst;
    /** the relationship ids of the source sheet that were imported, and what they are in the other sheet */
    private final Map<String, String> ids = new HashMap<>();
    /** the parts that were copied to the package of the other sheet */
    private final Map<PackagePartName, PackagePart> parts = new HashMap<>();
    private boolean vmlCopied;

    XSLFRelationImporter(XSLFSheet src, XSLFSheet dst) {
        this.src = src;
        this.dst = dst;
    }

    /**
     * To be called for copied shapes before {@link XSLFShape#copy(XSLFShape)} is called for them
     *
     * @param copied a shape tree or a shape, copied from the source sheet
     */
    void beforeShapes(XmlObject copied) {
        run(copied, Pass.BEFORE_SHAPES);
    }

    /**
     * To be called for copied shapes after {@link XSLFShape#copy(XSLFShape)} was called for them
     *
     * @param copied a shape tree or a shape, copied from the source sheet
     */
    void afterShapes(XmlObject copied) {
        run(copied, Pass.TEXT_OF_SHAPES);
    }

    /**
     * To be called for copied xml that is not of shapes
     *
     * @param copied an element copied from the source sheet
     */
    void all(XmlObject copied) {
        run(copied, Pass.ALL);
    }

    private void run(XmlObject copied, Pass pass) {
        List<XmlObject> remove = new ArrayList<>();
        try (XmlCursor cur = copied.newCursor()) {
            if (cur.isStartdoc()) {
                cur.toFirstChild();
            }
            walk(cur, pass, new QName[3], false, 0, false, remove);
        }
        for (XmlObject xo : remove) {
            try (XmlCursor cur = xo.newCursor()) {
                cur.removeXml();
            }
        }
    }

    /**
     * @param cur at the start of an element
     * @param parents the names of the parent of the element, of its parent and of the parent of that
     * @param alternate whether the element is in a {@code mc:AlternateContent}, whose shapes are
     *        not shapes of the sheet that can be changed
     * @param graphicData in how many {@code a:graphicData} the element is: what is in one are
     *        not shapes of the sheet
     * @param text whether the element is in the text of a shape of the sheet
     */
    private void walk(XmlCursor cur, Pass pass, QName[] parents, boolean alternate, int graphicData,
            boolean text, List<XmlObject> remove) {
        QName name = cur.getName();
        boolean ofShape = pass != Pass.ALL && !alternate && graphicData == 0;
        if (ofShape && !text && is(name, P_NS, "txBody")) {
            if (pass == Pass.BEFORE_SHAPES) {
                return;
            }
            text = true;
        }
        if (is(name, P_NS, "custDataLst")) {
            // as for pictures, the tags of a shape are not copied
            if (pass != Pass.TEXT_OF_SHAPES) {
                remove.add(cur.getObject());
            }
            return;
        }

        boolean handle = pass != Pass.TEXT_OF_SHAPES || text;
        boolean descend = true;
        if (handle) {
            List<QName> attributes = new ArrayList<>();
            cur.push();
            for (boolean b = cur.toFirstAttribute(); b; b = cur.toNextAttribute()) {
                if (REL_NS.equals(cur.getName().getNamespaceURI())) {
                    attributes.add(cur.getName());
                }
            }
            cur.pop();
            String oldDiagramData = null;
            for (QName attribute : attributes) {
                String id = cur.getAttributeText(attribute);
                if (id == null || id.isEmpty()) {
                    continue;
                }
                if (doneByShape(name, attribute.getLocalPart(), parents, ofShape, text, alternate, graphicData)) {
                    // a picture shape also does the pictures of the extensions of its picture
                    descend &= !is(parents[0], P_NS, "blipFill");
                    continue;
                }
                if (is(name, DIAGRAM_NS, "relIds") && "dm".equals(attribute.getLocalPart())) {
                    oldDiagramData = id;
                }
                cur.setAttributeText(attribute, importRelation(id));
            }
            if (oldDiagramData != null) {
                importDiagramDrawing(ids.get(oldDiagramData));
            }
            if (is(name, P_NS, "oleObj") || is(name, P_NS, "control")) {
                importVmlDrawings();
            }
        }

        if (!descend) {
            return;
        }
        boolean inAlternate = alternate || is(name, PackageNamespaces.MARKUP_COMPATIBILITY, "AlternateContent");
        int inGraphicData = graphicData + (is(name, A_NS, "graphicData") ? 1 : 0);
        QName[] childParents = { name, parents[0], parents[1] };
        cur.push();
        for (boolean b = cur.toFirstChild(); b; b = cur.toNextSibling()) {
            walk(cur, pass, childParents, inAlternate, inGraphicData, text, remove);
        }
        cur.pop();
    }

    /**
     * Whether {@link XSLFShape#copy(XSLFShape)} of a shape of the sheet imports the relationship
     */
    private static boolean doneByShape(QName name, String attribute, QName[] parents, boolean ofShape,
            boolean text, boolean alternate, int graphicData) {
        if (text) {
            // the links of text runs
            return "id".equals(attribute) && is(parents[0], A_NS, "rPr")
                    && (is(name, A_NS, "hlinkClick") || is(name, A_NS, "hlinkMouseOver"));
        }
        if (is(name, CHART_NS, "chart")) {
            // the chart of a graphic frame
            return "id".equals(attribute) && !alternate && graphicData == 1 && is(parents[0], A_NS, "graphicData");
        }
        if (!ofShape) {
            return false;
        }
        if (is(name, A_NS, "hlinkClick") || is(name, A_NS, "hlinkHover")) {
            return "id".equals(attribute) && is(parents[0], P_NS, "cNvPr");
        }
        if (is(name, A_NS, "blip") && "embed".equals(attribute)) {
            // the picture of a picture shape, and the picture a shape is filled with
            return (is(parents[0], P_NS, "blipFill") && is(parents[1], P_NS, "pic"))
                    || (is(parents[0], A_NS, "blipFill") && is(parents[1], P_NS, "spPr")
                        && (is(parents[2], P_NS, "sp") || is(parents[2], P_NS, "cxnSp") || is(parents[2], P_NS, "pic")));
        }
        return false;
    }

    private static boolean is(QName name, String namespace, String localPart) {
        return name != null && localPart.equals(name.getLocalPart()) && namespace.equals(name.getNamespaceURI());
    }

    /**
     * Gives the sheet the xml was copied to a relationship that is the same as one of the
     * source sheet.
     *
     * @param id the id of a relationship of the source sheet
     * @return the id of the relationship of the other sheet, empty if the source sheet does
     *         not have the relationship
     */
    String importRelation(String id) {
        String imported = ids.get(id);
        if (imported == null) {
            imported = doImportRelation(id);
            ids.put(id, imported);
        }
        return imported;
    }

    private String doImportRelation(String id) {
        PackagePart srcPart = src.getPackagePart();
        PackagePart dstPart = dst.getPackagePart();
        PackageRelationship rel = srcPart.getRelationship(id);
        if (rel == null) {
            // an id that is left could be the id of something else in the other sheet
            LOG.atWarn().log("the relationship {} of copied content is not there, it is dropped", id);
            return "";
        }
        if (rel.getTargetMode() == TargetMode.EXTERNAL) {
            return dstPart.addExternalRelationship(rel.getTargetURI().toString(), rel.getRelationshipType()).getId();
        }
        try {
            POIXMLDocumentPart part = src.getRelationById(id);
            if (part instanceof XSLFPictureData picture && picture.getType() != null) {
                return dst.importBlip(id, src);
            }
            if (part instanceof XSLFSlide slide) {
                // as XSLFHyperlink does for the links of shapes
                return dst.importSlideLink(slide);
            }
            PackagePart target = srcPart.getRelatedPart(rel);
            // the data of a diagram refers to a relationship of its slide, so each slide needs its own
            boolean share = srcPart.getPackage() == dstPart.getPackage()
                    && !rel.getRelationshipType().endsWith(DIAGRAM_DATA_REL);
            if (!share) {
                target = copyPart(target);
            }
            return dstPart.addRelationship(target.getPartName(), TargetMode.INTERNAL, rel.getRelationshipType()).getId();
        } catch (InvalidFormatException | IOException | RuntimeException e) {
            LOG.atWarn().withThrowable(e).log("the part of relationship {} of copied content cannot be copied, it is dropped", id);
            return "";
        }
    }

    /**
     * Copies a part to the package of the other sheet as it is, with the parts it refers to,
     * under a name that is free there.
     */
    private PackagePart copyPart(PackagePart part) throws InvalidFormatException, IOException {
        PackagePart copy = parts.get(part.getPartName());
        if (copy != null) {
            return copy;
        }
        OPCPackage pkg = dst.getPackagePart().getPackage();
        copy = pkg.createPart(freeName(pkg, part.getPartName()), part.getContentType());
        parts.put(part.getPartName(), copy);
        try (InputStream is = part.getInputStream(); OutputStream os = copy.getOutputStream()) {
            IOUtils.copy(is, os);
        }
        boolean samePackage = part.getPackage() == pkg;
        for (PackageRelationship rel : part.getRelationships()) {
            // the ids are kept, as the content of the part has them
            if (rel.getTargetMode() == TargetMode.EXTERNAL) {
                copy.addExternalRelationship(rel.getTargetURI().toString(), rel.getRelationshipType(), rel.getId());
                continue;
            }
            PackagePart target = part.getRelatedPart(rel);
            if (target.getContentType().contains(".presentationml.")) {
                // not a slide or what a slide is made from
                continue;
            }
            copy.addRelationship((samePackage ? target : copyPart(target)).getPartName(), TargetMode.INTERNAL,
                    rel.getRelationshipType(), rel.getId());
        }
        return copy;
    }

    /**
     * @return the name if no part of the package has it, or else the name with another number
     */
    static PackagePartName freeName(OPCPackage pkg, PackagePartName name) throws InvalidFormatException {
        if (!pkg.containPart(name)) {
            return name;
        }
        Matcher m = NUMBERED_NAME.matcher(name.getName());
        if (!m.matches()) {
            throw new InvalidFormatException("Unexpected part name " + name.getName());
        }
        String extension = m.group(3) == null ? "" : m.group(3);
        for (int i = 1; ; i++) {
            PackagePartName free = PackagingURIHelper.createPartName(m.group(1) + i + extension);
            if (!pkg.containPart(free)) {
                return free;
            }
        }
    }

    /**
     * The data of a diagram says which relationship of its slide is to the drawing of the
     * diagram, the shapes that PowerPoint made from the data.
     *
     * @param dataId the id of the relationship of the other sheet to the copied data
     */
    private void importDiagramDrawing(String dataId) {
        if (dataId == null || dataId.isEmpty()) {
            return;
        }
        try {
            PackagePart dstPart = dst.getPackagePart();
            PackagePart data = dstPart.getRelatedPart(dstPart.getRelationship(dataId));
            XmlObject xml;
            try (InputStream is = data.getInputStream()) {
                xml = XmlObject.Factory.parse(is, DEFAULT_XML_OPTIONS);
            }
            boolean changed = false;
            for (XmlObject ext : xml.selectPath("declare namespace dsp='" + DIAGRAM_DRAWING_NS + "' $this//dsp:dataModelExt")) {
                try (XmlCursor cur = ext.newCursor()) {
                    QName relId = new QName("relId");
                    String id = cur.getAttributeText(relId);
                    if (id != null && !id.isEmpty()) {
                        cur.setAttributeText(relId, importRelation(id));
                        changed = true;
                    }
                }
            }
            if (changed) {
                // what is written to a part is added to what it has
                data.clear();
                try (OutputStream os = data.getOutputStream()) {
                    xml.save(os, DEFAULT_XML_OPTIONS);
                }
            }
        } catch (InvalidFormatException | IOException | XmlException e) {
            throw new POIXMLException(e);
        }
    }

    /**
     * An OLE object or a control can refer to a shape of a VML drawing of its sheet, which
     * has no id in the xml of the sheet
     */
    private void importVmlDrawings() {
        if (vmlCopied) {
            return;
        }
        vmlCopied = true;
        try {
            for (PackageRelationship rel : src.getPackagePart().getRelationshipsByType(XSLFRelation.VML_DRAWING.getRelation())) {
                importRelation(rel.getId());
            }
        } catch (InvalidFormatException e) {
            throw new POIXMLException(e);
        }
    }
}
