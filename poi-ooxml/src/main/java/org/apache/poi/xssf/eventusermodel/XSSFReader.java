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
package org.apache.poi.xssf.eventusermodel;

import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.parsers.ParserConfigurationException;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.exceptions.OpenXML4JException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagePartName;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.PackageRelationshipCollection;
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.util.StringUtil;
import org.apache.poi.util.XMLHelper;
import org.apache.poi.xssf.model.*;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFRelation;
import org.apache.poi.xssf.usermodel.XSSFShape;
import org.apache.xmlbeans.XmlException;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.DefaultHandler;

/**
 * This class makes it easy to get at individual parts
 * of an OOXML .xlsx file, suitable for low memory sax
 * parsing or similar.
 * It makes up the core part of the EventUserModel support
 * for XSSF.
 */
public class XSSFReader {

    private static final Set<String> WORKSHEET_RELS =
            Collections.unmodifiableSet(new HashSet<>(
                    Arrays.asList(XSSFRelation.WORKSHEET.getRelation(),
                            XSSFRelation.WORKSHEET.getStrictRelation(),
                            XSSFRelation.CHARTSHEET.getRelation(),
                            XSSFRelation.CHARTSHEET.getStrictRelation(),
                            XSSFRelation.MACRO_SHEET_XML.getRelation())
            ));
    private static final Logger LOGGER = PoiLogManager.getLogger(XSSFReader.class);

    protected OPCPackage pkg;
    protected PackagePart workbookPart;
    protected boolean useReadOnlySharedStringsTable;

    /**
     * Creates a new XSSFReader, for the given package
     *
     * @throws OpenXML4JException if the package format is invalid
     * @throws IOException if there is an I/O issue reading the data
     */
    public XSSFReader(OPCPackage pkg) throws IOException, OpenXML4JException {
        this(pkg, false);
    }

    /**
     * Creates a new XSSFReader, for the given package
     *
     * @param pkg an {@code OPCPackage} representing a spreasheet file
     * @param allowStrictOoxmlFiles whether to try to handle Strict OOXML format files
     * @throws OpenXML4JException if the package format is invalid
     * @throws IOException if there is an I/O issue reading the data
     */
    public XSSFReader(OPCPackage pkg, boolean allowStrictOoxmlFiles) throws IOException, OpenXML4JException {
        this.pkg = pkg;

        PackageRelationship coreDocRelationship = this.pkg.getRelationshipsByType(
                PackageRelationshipTypes.CORE_DOCUMENT).getRelationship(0);

        // strict OOXML likely not fully supported, see #57699
        // this code is similar to POIXMLDocumentPart.getPartFromOPCPackage(), but I could not combine it
        // easily due to different return values
        if (coreDocRelationship == null) {
            if (allowStrictOoxmlFiles) {
                coreDocRelationship = this.pkg.getRelationshipsByType(
                        PackageRelationshipTypes.STRICT_CORE_DOCUMENT).getRelationship(0);
            } else if (this.pkg.getRelationshipsByType(
                    PackageRelationshipTypes.STRICT_CORE_DOCUMENT).getRelationship(0) != null) {
                throw new POIXMLException("Strict OOXML isn't currently supported, please see bug #57699");
            }

            if (coreDocRelationship == null) {
                throw new POIXMLException("OOXML file structure broken/invalid - no core document found!");
            }
        }

        // Get the part that holds the workbook
        workbookPart = this.pkg.getPart(coreDocRelationship);
    }

    /**
     * Controls whether {@link #getSharedStringsTable()} uses {@link SharedStringsTable}
     * or {@link ReadOnlySharedStringsTable}.
     *
     * @param useReadOnlySharedStringsTable if true, the ReadOnlySharedStringsTable is used,
     *                                      SharedStringsTable otherwise
     * @since 5.2.0
     */
    public void setUseReadOnlySharedStringsTable(boolean useReadOnlySharedStringsTable) {
        this.useReadOnlySharedStringsTable = useReadOnlySharedStringsTable;
    }

    /**
     * @return whether {@link #getSharedStringsTable()} uses {@link SharedStringsTable}
     * or {@link ReadOnlySharedStringsTable}.
     * @since 5.2.0
     */
    public boolean useReadOnlySharedStringsTable() {
        return useReadOnlySharedStringsTable;
    }

    /**
     * Opens up the Shared Strings Table, parses it, and
     * returns a handy object for working with
     * shared strings.
     *
     * @return {@link SharedStrings}
     * @throws InvalidFormatException if the shared strings data format is invalid
     * @throws IOException if there is an I/O issue reading the data
     * @see #setUseReadOnlySharedStringsTable(boolean)
     */
    public SharedStrings getSharedStringsTable() throws IOException, InvalidFormatException {
        ArrayList<PackagePart> parts = pkg.getPartsByContentType(XSSFRelation.SHARED_STRINGS.getContentType());
        try {
            return parts.isEmpty() ? null :
                    useReadOnlySharedStringsTable ? new ReadOnlySharedStringsTable(parts.get(0)) :
                            new SharedStringsTable(parts.get(0));
        } catch (SAXException se) {
            throw new InvalidFormatException("Failed to parse SharedStringsTable", se);
        }
    }

    /**
     * Opens up the Styles Table, parses it, and
     * returns a handy object for working with cell styles
     *
     * @return {@link StylesTable}
     * @throws InvalidFormatException if the styles data format is invalid
     * @throws IOException if there is an I/O issue reading the data
     */
    public StylesTable getStylesTable() throws IOException, InvalidFormatException {
        ArrayList<PackagePart> parts = pkg.getPartsByContentType(XSSFRelation.STYLES.getContentType());
        if (parts.isEmpty()) return null;

        // Create the Styles Table, and associate the Themes if present
        StylesTable styles = new StylesTable(parts.get(0));
        parts = pkg.getPartsByContentType(XSSFRelation.THEME.getContentType());
        if (!parts.isEmpty()) {
            styles.setTheme(new ThemesTable(parts.get(0)));
        }
        return styles;
    }


    /**
     * Returns an InputStream to read the contents of the
     * shared strings table.
     *
     * @return input stream
     * @throws InvalidFormatException if the shared string data format is invalid
     * @throws IOException if there is an I/O issue reading the data
     */
    public InputStream getSharedStringsData() throws IOException, InvalidFormatException {
        return XSSFRelation.SHARED_STRINGS.getContents(workbookPart);
    }

    /**
     * Returns an InputStream to read the contents of the
     * styles table.
     *
     * @return input stream
     * @throws InvalidFormatException if the styles data format is invalid
     * @throws IOException if there is an I/O issue reading the data
     */
    public InputStream getStylesData() throws IOException, InvalidFormatException {
        return XSSFRelation.STYLES.getContents(workbookPart);
    }

    /**
     * Returns an InputStream to read the contents of the
     * themes table.
     *
     * @return input stream
     * @throws InvalidFormatException if the themes data format is invalid
     * @throws IOException if there is an I/O issue reading the data
     */
    public InputStream getThemesData() throws IOException, InvalidFormatException {
        return XSSFRelation.THEME.getContents(workbookPart);
    }

    /**
     * Returns an InputStream to read the contents of the
     * main Workbook, which contains key overall data for
     * the file, including sheet definitions.
     *
     * @return input stream
     * @throws InvalidFormatException if the sheet data format is invalid
     * @throws IOException if there is an I/O issue reading the data
     */
    public InputStream getWorkbookData() throws IOException, InvalidFormatException {
        return workbookPart.getInputStream();
    }

    /**
     * Whether the workbook uses the 1904 date system: the <code>date1904</code>
     * attribute of &lt;workbookPr&gt;.
     *
     * @return <code>true</code> if dates count from 1904, <code>false</code> if they
     *  count from 1900
     * @throws IOException when there's a problem with the workbook part's stream,
     *  or the package has no workbook part
     * @since 6.1.0
     */
    public boolean isDate1904() throws IOException {
        if (workbookPart == null) {
            throw new IOException("Cannot read the date system with missing package part for workbook");
        }
        boolean[] date1904 = new boolean[1];
        try (InputStream stream = workbookPart.getInputStream()) {
            XMLReader xmlReader = XMLHelper.newXMLReader();
            xmlReader.setContentHandler(new DefaultHandler() {
                @Override
                public void startElement(String uri, String localName, String qName, Attributes attrs) {
                    if ("workbookPr".equals(localName)) {
                        String value = attrs.getValue("date1904");
                        date1904[0] = "1".equals(value) || "true".equals(value);
                    }
                }
            });
            xmlReader.parse(new InputSource(stream));
        } catch (ParserConfigurationException | SAXException e) {
            throw new POIXMLException(e);
        }
        return date1904[0];
    }

    /**
     * Returns an InputStream to read the contents of the
     * specified Sheet.
     *
     * @param relId The relationId of the sheet, from a r:id on the workbook
     * @throws InvalidFormatException if the sheet data format is invalid
     * @throws IOException if there is an I/O issue reading the data
     */
    public InputStream getSheet(String relId) throws IOException, InvalidFormatException {
        return getSheetPart(relId).getInputStream();
    }

    /**
     * Returns the package part for the specified Sheet.
     *
     * @param relId The relationId of the sheet, from a r:id on the workbook
     * @return the package part holding the sheet data
     * @throws InvalidFormatException if the sheet data format is invalid
     * @throws IllegalArgumentException if there is no sheet with this relationId
     * @since 6.0.0
     */
    public PackagePart getSheetPart(String relId) throws InvalidFormatException {
        PackageRelationship rel = workbookPart.getRelationship(relId);
        if (rel == null) {
            throw new IllegalArgumentException("No Sheet found with r:id " + relId);
        }

        PackagePartName relName = PackagingURIHelper.createPartName(rel.getTargetURI());
        PackagePart sheet = pkg.getPart(relName);
        if (sheet == null) {
            throw new IllegalArgumentException("No data found for Sheet with r:id " + relId);
        }
        return sheet;
    }

    /**
     * Returns the comments part associated with a sheet.
     *
     * @param sheetPart the package part holding the sheet data
     * @param allowStrictOoxmlFiles whether to also look for the Strict OOXML comments relationship.
     *     Note that the returned part is then in Strict OOXML format and {@link CommentsTable}
     *     cannot parse it directly.
     * @return the comments part, or null if the sheet has no comments or the part is missing
     * @throws InvalidFormatException if the relationship target is not a valid part name
     * @since 6.0.0
     */
    public static PackagePart getSheetCommentsPart(PackagePart sheetPart, boolean allowStrictOoxmlFiles)
            throws InvalidFormatException {
        // Do we have a comments relationship? (Only ever one if so)
        PackageRelationshipCollection commentsList =
                getRelationshipsByType(sheetPart, XSSFRelation.SHEET_COMMENTS, allowStrictOoxmlFiles);
        if (commentsList.isEmpty()) {
            return null;
        }
        PackageRelationship comments = commentsList.getRelationship(0);
        if (comments == null) {
            LOGGER.warn("Failed to find sheet comments packageRelationship");
            return null;
        }
        PackagePartName commentsName = PackagingURIHelper.createPartName(comments.getTargetURI());
        PackagePart commentsPart = sheetPart.getPackage().getPart(commentsName);
        if (commentsPart == null) {
            LOGGER.warn("Failed to find sheet comments: {}", commentsName);
        }
        return commentsPart;
    }

    /**
     * Returns the drawing parts associated with a sheet. Missing parts, external targets and
     * targets that are not valid part names are skipped, and a part targeted by several
     * relationships is only returned once.
     *
     * @param sheetPart the package part holding the sheet data
     * @param allowStrictOoxmlFiles whether to also look for the Strict OOXML drawing relationship.
     *     Note that the returned parts are then in Strict OOXML format and {@link XSSFDrawing}
     *     cannot parse them directly.
     * @return the drawing parts, never null
     * @throws InvalidFormatException if the relationships of the sheet cannot be read
     * @since 6.0.0
     */
    public static List<PackagePart> getSheetDrawingParts(PackagePart sheetPart, boolean allowStrictOoxmlFiles)
            throws InvalidFormatException {
        PackageRelationshipCollection drawingsList =
                getRelationshipsByType(sheetPart, XSSFRelation.DRAWINGS, allowStrictOoxmlFiles);
        List<PackagePart> drawingParts = new ArrayList<>();
        Set<PackagePartName> seen = new HashSet<>();
        for (PackageRelationship drawings : drawingsList) {
            if (drawings.getTargetMode() == TargetMode.EXTERNAL) {
                // a drawing has to be a part of the package
                LOGGER.atWarn().log("External drawing target: {}. Skipping it.", drawings.getTargetURI());
                continue;
            }
            PackagePartName drawingsName;
            try {
                drawingsName = PackagingURIHelper.createPartName(drawings.getTargetURI());
            } catch (InvalidFormatException | IllegalArgumentException e) {
                // one bad relationship shouldn't hide the valid drawings of the sheet.
                // The target can't be logged here, as an internal target that is an absolute URI
                // fails when it is resolved. No stack trace, as a file can hold many of these.
                LOGGER.atWarn().log("Invalid drawing target of relationship {}: {}. Skipping it.",
                        drawings.getId(), e.getMessage());
                continue;
            }
            if (!seen.add(drawingsName)) {
                // several relationships can target the same part, return it only once
                continue;
            }
            PackagePart drawingsPart = sheetPart.getPackage().getPart(drawingsName);
            if (drawingsPart == null) {
                //parts can go missing; Excel ignores them silently -- TIKA-2134
                LOGGER.atWarn().log("Missing drawing: {}. Skipping it.", drawingsName);
                continue;
            }
            drawingParts.add(drawingsPart);
        }
        return drawingParts;
    }

    private static PackageRelationshipCollection getRelationshipsByType(
            PackagePart part, XSSFRelation relation, boolean allowStrictOoxmlFiles) throws InvalidFormatException {
        PackageRelationshipCollection rels = part.getRelationshipsByType(relation.getRelation());
        if (rels.isEmpty() && allowStrictOoxmlFiles && relation.getStrictRelation() != null) {
            rels = part.getRelationshipsByType(relation.getStrictRelation());
        }
        return rels;
    }

    /**
     * Returns an Iterator which will let you get at all the
     * different Sheets in turn.
     * Each sheet's InputStream is only opened when fetched
     * from the Iterator. It's up to you to close the
     * InputStreams when done with each one.
     *
     * @throws InvalidFormatException if the sheet data format is invalid
     * @throws IOException if there is an I/O issue reading the data
     * @see #getSheetIterator()
     */
    public Iterator<InputStream> getSheetsData() throws IOException, InvalidFormatException {
        return getSheetIterator();
    }

    /**
     * Returns an Iterator which will let you get at all the
     * different Sheets in turn.
     * Each sheet's InputStream is only opened when fetched
     * from the Iterator. It's up to you to close the
     * InputStreams when done with each one.
     *
     * @throws InvalidFormatException if the sheet data format is invalid
     * @throws IOException if there is an I/O issue reading the data
     * @since 5.4.0
     */
    public SheetIterator getSheetIterator() throws IOException, InvalidFormatException {
        return new SheetIterator(workbookPart);
    }

    /**
     * Iterator over sheet data.
     */
    public static class SheetIterator implements Iterator<InputStream> {

        /**
         * Maps relId and the corresponding PackagePart
         */
        protected final Map<String, PackagePart> sheetMap;

        /**
         * Current sheet reference
         */
        protected XSSFSheetRef xssfSheetRef;

        /**
         * Iterator over CTSheet objects, returns sheets in {@code logical} order.
         * We can't rely on the Ooxml4J's relationship iterator because it returns objects in physical order,
         * i.e. as they are stored in the underlying package
         */
        protected final Iterator<XSSFSheetRef> sheetIterator;

        private final List<XSSFSheetRef> sheetRefs;

        /**
         * Shapes of the drawings parsed so far, by drawing part name. Several sheets can
         * point at the same drawing and {@link #getShapes()} can be called more than once
         * per sheet, each drawing is parsed only once. A drawing that could not be parsed
         * has an empty list, so that it is not parsed again either.
         * <p>
         * The shapes are softly referenced: this is a streaming reader, and a workbook with
         * many sheets, each with a drawing of its own, must not need all of them in memory
         * for as long as the iterator is used. A drawing that was reclaimed is parsed again.
         */
        private final Map<PackagePartName, SoftReference<List<XSSFShape>>> shapesByDrawing = new HashMap<>();

        /**
         * Construct a new SheetIterator
         *
         * @param wb package part holding workbook.xml
         * @throws InvalidFormatException if the sheet data format is invalid
         * @throws IOException if there is an I/O issue reading the data
         */
        protected SheetIterator(PackagePart wb) throws IOException, InvalidFormatException {
            if (wb == null) {
                throw new InvalidFormatException("Cannot create sheet-iterator with missing package part for workbook");
            }

            /*
             * The order of sheets is defined by the order of CTSheet elements in workbook.xml
             */
            //step 1. Map sheet's relationship Id and the corresponding PackagePart
            sheetMap = new HashMap<>();
            OPCPackage pkg = wb.getPackage();
            Set<String> worksheetRels = getSheetRelationships();
            for (PackageRelationship rel : wb.getRelationships()) {
                String relType = rel.getRelationshipType();
                if (worksheetRels.contains(relType)) {
                    PackagePartName relName = PackagingURIHelper.createPartName(rel.getTargetURI());
                    sheetMap.put(rel.getId(), pkg.getPart(relName));
                }
            }
            //step 2. Read array of CTSheet elements, keep them as a list
            //and construct an iterator
            List<XSSFSheetRef> refs = new ArrayList<>();
            createSheetIteratorFromWB(wb).forEachRemaining(refs::add);
            sheetRefs = Collections.unmodifiableList(refs);
            sheetIterator = sheetRefs.iterator();
        }

        /**
         * Returns all the sheet references, in {@code logical} order, regardless of the
         * position of this iterator. Use with {@link #getSheetPart(XSSFSheetRef)} for
         * random access to the sheets.
         *
         * @return unmodifiable list of the sheet references
         * @since 6.0.0
         */
        public List<XSSFSheetRef> getSheetRefs() {
            return sheetRefs;
        }

        /**
         * Returns the package part for a sheet, regardless of the position of this iterator.
         *
         * @param sheetRef one of the sheet references returned by {@link #getSheetRefs()}
         * @return the package part holding the sheet data, or null if it is missing
         * @since 6.0.0
         */
        public PackagePart getSheetPart(XSSFSheetRef sheetRef) {
            return sheetMap.get(sheetRef.getId());
        }

        protected Iterator<XSSFSheetRef> createSheetIteratorFromWB(PackagePart wb) throws IOException {

            XMLSheetRefReader xmlSheetRefReader = new XMLSheetRefReader();
            XMLReader xmlReader;
            try {
                xmlReader = XMLHelper.newXMLReader();
            } catch (ParserConfigurationException | SAXException e) {
                throw new POIXMLException(e);
            }
            xmlReader.setContentHandler(xmlSheetRefReader);
            try (InputStream stream = wb.getInputStream()) {
                xmlReader.parse(new InputSource(stream));
            } catch (SAXException e) {
                throw new POIXMLException(e);
            }

            List<XSSFSheetRef> validSheets = new ArrayList<>();
            for (XSSFSheetRef xssfSheetRef : xmlSheetRefReader.getSheetRefs()) {
                //if there's no relationship id, silently skip the sheet
                String sheetId = xssfSheetRef.getId();
                if (sheetId != null && !sheetId.isEmpty()) {
                    validSheets.add(xssfSheetRef);
                }
            }
            return validSheets.iterator();
        }

        /**
         * Gets string representations of relationships
         * that are sheet-like.  Added to allow subclassing
         * by XSSFBReader.  This is used to decide what
         * relationships to load into the sheetRefs
         *
         * @return all relationships that are sheet-like
         */
        protected Set<String> getSheetRelationships() {
            return WORKSHEET_RELS;
        }

        /**
         * Returns {@code true} if the iteration has more elements.
         *
         * @return {@code true} if the iterator has more elements.
         */
        @Override
        public boolean hasNext() {
            return sheetIterator.hasNext();
        }

        /**
         * Returns input stream of the next sheet in the iteration
         *
         * @return input stream of the next sheet in the iteration
         * @throws POIXMLException if the sheet part is invalid
         */
        @Override
        public InputStream next() {
            if (!sheetIterator.hasNext()) {
                throw new IllegalStateException("Cannot get next from iterator");
            }

            xssfSheetRef = sheetIterator.next();

            String sheetId = xssfSheetRef.getId();
            try {
                PackagePart sheetPkg = sheetMap.get(sheetId);
                if (sheetPkg == null) {
                    throw new POIXMLException("Failed to find sheet package for sheetId=" + sheetId);
                }
                return sheetPkg.getInputStream();
            } catch (IOException e) {
                throw new POIXMLException(e);
            }
        }

        /**
         * Returns name of the current sheet
         *
         * @return name of the current sheet
         */
        public String getSheetName() {
            return xssfSheetRef.getName();
        }

        /**
         * Returns the comments associated with this sheet,
         * or null if there aren't any
         */
        public Comments getSheetComments() {
            try {
                PackagePart commentsPart = XSSFReader.getSheetCommentsPart(getSheetPart(), false);
                return commentsPart == null ? null : parseComments(commentsPart);
            } catch (InvalidFormatException|IOException e) {
                LOGGER.atWarn().withThrowable(e).log("Failed to load sheet comments");
                return null;
            }
        }

        //to allow subclassing
        protected Comments parseComments(PackagePart commentsPart) throws IOException {
            return new CommentsTable(commentsPart);
        }

        /**
         * Returns the shapes associated with this sheet, an empty list if it has none,
         * or null if the drawing relationships of the sheet cannot be read.
         * A drawing that cannot be parsed is skipped, so that it doesn't hide the shapes
         * of the other drawings of the sheet.
         * Each drawing is parsed once per iterator, so sheets sharing a drawing
         * or repeated calls for one sheet don't parse it again.
         * <p>
         * As a consequence, the returned list is a new one but the shapes in it are shared
         * between the calls for this sheet and with the other sheets using the same drawing:
         * a change made to a shape is seen by all of them, so the shapes should be treated
         * as read-only.
         */
        public List<XSSFShape> getShapes() {
            List<XSSFShape> shapes = new LinkedList<>();
            try {
                for (PackagePart drawingsPart : XSSFReader.getSheetDrawingParts(getSheetPart(), false)) {
                    shapes.addAll(getShapes(drawingsPart));
                }
            } catch (InvalidFormatException e) {
                LOGGER.atWarn().withThrowable(e).log("Failed to load shapes");
                return null;
            }
            return shapes;
        }

        private List<XSSFShape> getShapes(PackagePart drawingsPart) {
            PackagePartName drawingsName = drawingsPart.getPartName();
            SoftReference<List<XSSFShape>> cached = shapesByDrawing.get(drawingsName);
            List<XSSFShape> shapes = (cached == null) ? null : cached.get();
            if (shapes == null) {
                try {
                    shapes = new XSSFDrawing(drawingsPart).getShapes();
                } catch (XmlException|IOException e) {
                    LOGGER.atWarn().withThrowable(e).log("Failed to load the shapes of drawing {}. Skipping it.", drawingsName);
                    shapes = Collections.emptyList();
                }
                shapesByDrawing.put(drawingsName, new SoftReference<>(shapes));
            }
            return shapes;
        }

        public PackagePart getSheetPart() {
            String sheetId = xssfSheetRef.getId();
            return sheetMap.get(sheetId);
        }

        /**
         * We're read only, so remove isn't supported
         */
        @Override
        public void remove() {
            throw new IllegalStateException("Not supported");
        }
    }

    public static final class XSSFSheetRef {
        //do we need to store sheetId, too?
        private final String id;
        private final String name;

        public XSSFSheetRef(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }
    }

    //scrapes sheet reference info and order from workbook.xml
    public static class XMLSheetRefReader extends DefaultHandler {
        private static final String SHEET = "sheet";
        private static final String ID = "id";
        private static final String NAME = "name";

        private final List<XSSFSheetRef> sheetRefs = new LinkedList<>();

        // read <sheet name="Sheet6" sheetId="4" r:id="rId6"/>
        // and add XSSFSheetRef(id="rId6", name="Sheet6") to sheetRefs
        @Override
        public void startElement(String uri, String localName, String qName, Attributes attrs) throws SAXException {
            if (StringUtil.equalsIgnoreCase(localName, SHEET)) {
                String name = null;
                String id = null;
                for (int i = 0; i < attrs.getLength(); i++) {
                    final String attrName = attrs.getLocalName(i);
                    if (StringUtil.equalsIgnoreCase(attrName, NAME)) {
                        name = attrs.getValue(i);
                    } else if (StringUtil.equalsIgnoreCase(attrName, ID)) {
                        id = attrs.getValue(i);
                    }
                    if (name != null && id != null) {
                        sheetRefs.add(new XSSFSheetRef(id, name));
                        break;
                    }
                }
            }
        }

        public List<XSSFSheetRef> getSheetRefs() {
            return Collections.unmodifiableList(sheetRefs);
        }
    }
}
