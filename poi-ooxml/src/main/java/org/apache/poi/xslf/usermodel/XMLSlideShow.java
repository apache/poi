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

import org.openxmlformats.schemas.presentationml.x2006.main.CTCustomShowList;
import org.openxmlformats.schemas.presentationml.x2006.main.CTExtensionList;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCustomerDataList;
import com.microsoft.schemas.office.powerpoint.x2010.main.CTSectionSlideIdListEntry;
import javax.xml.namespace.QName;
import java.util.UUID;
import java.awt.Dimension;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.apache.logging.log4j.Logger;
import org.apache.poi.POIException;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocument;
import com.microsoft.schemas.office.powerpoint.x2010.main.CTSection;
import com.microsoft.schemas.office.powerpoint.x2010.main.CTSectionList;
import com.microsoft.schemas.office.powerpoint.x2010.main.CTSectionSlideIdList;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.ooxml.util.POIXMLExtensionLists;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.ooxml.extractor.POIXMLPropertiesTextExtractor;
import org.apache.poi.ooxml.util.PackageHelper;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.exceptions.OpenXML4JException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.sl.usermodel.MasterSheet;
import org.apache.poi.sl.usermodel.PictureData.PictureType;
import org.apache.poi.sl.usermodel.SlideShow;
import org.apache.poi.util.Beta;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.Internal;
import org.apache.poi.util.MathUtil;
import org.apache.poi.util.NotImplemented;
import org.apache.poi.util.Units;
import org.apache.poi.util.XMLHelper;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCustomShow;
import org.openxmlformats.schemas.presentationml.x2006.main.CTNotesMasterIdList;
import org.openxmlformats.schemas.presentationml.x2006.main.CTNotesMasterIdListEntry;
import org.openxmlformats.schemas.presentationml.x2006.main.CTPresentation;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideIdList;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideIdListEntry;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideLayoutIdListEntry;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideMasterIdList;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideMasterIdListEntry;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideSize;
import org.openxmlformats.schemas.presentationml.x2006.main.PresentationDocument;

/**
 * High level representation of an ooxml slideshow.
 * This is the first object most users will construct whether
 * they are reading or writing a slideshow. It is also the
 * top level object for creating new slides/etc.
 */
@SuppressWarnings("WeakerAccess")
@Beta
public class XMLSlideShow extends POIXMLDocument
        implements SlideShow<XSLFShape, XSLFTextParagraph> {
    private static final String SLIDE_ZOOM_NS = "http://schemas.microsoft.com/office/powerpoint/2016/slidezoom";
    private static final String SECTION_ZOOM_NS = "http://schemas.microsoft.com/office/powerpoint/2016/sectionzoom";
    private static final String SUMMARY_ZOOM_NS = "http://schemas.microsoft.com/office/powerpoint/2016/summaryzoom";
    private static final String SECTIONS_URI = "{521415D9-36F7-43E2-AB2F-B90AF26B5E84}";
    private static final QName SECTION_LIST =
            new QName("http://schemas.microsoft.com/office/powerpoint/2010/main", "sectionLst", "p14");
    private static final Logger LOG = PoiLogManager.getLogger(XMLSlideShow.class);
    //arbitrarily selected; may need to increase
    private static final int DEFAULT_MAX_RECORD_LENGTH = 1_000_000;
    private static int MAX_RECORD_LENGTH = DEFAULT_MAX_RECORD_LENGTH;
    private static final int MAX_NODE_DEPTH = 1000;
    private static final Pattern GET_ALL_EMBEDDED_PARTS_PATTERN = Pattern.compile("/ppt/embeddings/.*?");
    private static final Pattern GET_PICTURE_DATA_PATTERN = Pattern.compile("/ppt/media/.*?");

    private CTPresentation _presentation;
    private final List<XSLFSlide> _slides = new ArrayList<>();
    private final List<XSLFSlideMaster> _masters = new ArrayList<>();
    private final List<XSLFPictureData> _pictures = new ArrayList<>();
    /** the masters, layouts and slides that were imported: the copy by what it is a copy of */
    private final Map<XSLFSheet, XSLFSheet> _imported = new WeakHashMap<>();
    /** the links to slides of other presentations that were not imported yet, by the slide */
    private final Map<XSLFSlide, List<PendingSlideLink>> _pendingSlideLinks = new WeakHashMap<>();
    private final List<XSLFChart> _charts = new ArrayList<>();
    private XSLFTableStyles _tableStyles;
    private XSLFNotesMaster _notesMaster;
    private XSLFCommentAuthors _commentAuthors;
    private XSLFAuthors _authors;
    private XSLFPresentationProperties _presentationProperties;
    private XSLFViewProperties _viewProperties;
    private XSLFHandoutMaster _handoutMaster;

    /**
     * @param length the max record length allowed for XMLSlideShow
     */
    public static void setMaxRecordLength(int length) {
        MAX_RECORD_LENGTH = length;
    }

    /**
     * @return the max record length allowed for XMLSlideShow
     */
    public static int getMaxRecordLength() {
        return MAX_RECORD_LENGTH;
    }

    public XMLSlideShow() {
        this(empty());
    }

    /**
     * @param pkg OPC package
     * @throws POIXMLException a RuntimeException that can be caused by invalid OOXML data
     * @throws IllegalStateException a number of other runtime exceptions can be thrown, especially if there are problems with the
     * input format
     */
    public XMLSlideShow(OPCPackage pkg) {
        super(pkg);

        try {
            if (getCorePart().getContentType().equals(XSLFRelation.THEME_MANAGER.getContentType())) {
                rebase(getPackage());
            }

            //build a tree of POIXMLDocumentParts, this presentation being the root
            load(XSLFFactory.getInstance());
        } catch (Exception e) {
            throw new POIXMLException(e);
        }
    }

    /**
     * @param stream InputStream, which is closed after it is read
     * @throws IOException If reading data from the stream fails
     * @throws POIXMLException a RuntimeException that can be caused by invalid OOXML data
     * @throws IllegalStateException a number of other runtime exceptions can be thrown, especially if there are problems with the
     * input format
     */
    public XMLSlideShow(InputStream stream) throws IOException {
        this(stream, true);
    }

    /**
     * @param stream InputStream
     * @param closeStream Whether to close the InputStream
     * @throws IOException If reading data from the stream fails
     * @throws POIXMLException a RuntimeException that can be caused by invalid OOXML data
     * @throws IllegalStateException a number of other runtime exceptions can be thrown, especially if there are problems with the
     * input format
     * @since 5.2.5
     */
    public XMLSlideShow(InputStream stream, boolean closeStream) throws IOException {
        this(PackageHelper.open(stream, closeStream));
    }

    static OPCPackage empty() {
        InputStream is = XMLSlideShow.class.getResourceAsStream("empty.pptx");
        if (is == null) {
            throw new POIXMLException("Missing resource 'empty.pptx'");
        }
        try {
            return OPCPackage.open(is);
        } catch (Exception e) {
            throw new POIXMLException(e);
        } finally {
            IOUtils.closeQuietly(is);
        }
    }

    @Override
    protected void onDocumentRead() throws IOException {
        try {
            try (InputStream stream = getCorePart().getInputStream()) {
                PresentationDocument doc = PresentationDocument.Factory.parse(stream, DEFAULT_XML_OPTIONS);
                _presentation = doc.getPresentation();
            }
            final int nodeDepth = XMLHelper.getDepthOfChildNodes(_presentation.getDomNode(), MAX_NODE_DEPTH);
            if (nodeDepth > MAX_NODE_DEPTH) {
                throw new IOException(String.format(Locale.ROOT,
                        "The document is too complex, it has a node depth of %s, which exceeds the maximum allowed of %s",
                        nodeDepth,
                        MAX_NODE_DEPTH));
            }

            Map<String, XSLFSlideMaster> masterMap = new HashMap<>();
            Map<String, XSLFSlide> shIdMap = new HashMap<>();
            Map<String, XSLFChart> chartMap = new HashMap<>();
            for (RelationPart rp : getRelationParts()) {
                POIXMLDocumentPart p = rp.getDocumentPart();
                if (p instanceof XSLFSlide xslfSlide) {
                    shIdMap.put(rp.getRelationship().getId(), xslfSlide);
                    for (POIXMLDocumentPart c : p.getRelations()) {
                        if (c instanceof XSLFChart xslfChart) {
                            chartMap.put(c.getPackagePart().getPartName().getName(), xslfChart);
                        }
                    }
                } else if (p instanceof XSLFSlideMaster xslfSlideMaster) {
                    masterMap.put(getRelationId(p), xslfSlideMaster);
                } else if (p instanceof XSLFTableStyles xslfTableStyles) {
                    _tableStyles = xslfTableStyles;
                } else if (p instanceof XSLFNotesMaster xslfNotesMaster) {
                    _notesMaster = xslfNotesMaster;
                } else if (p instanceof XSLFCommentAuthors xslfCommentAuthors) {
                    _commentAuthors = xslfCommentAuthors;
                } else if (p instanceof XSLFAuthors xslfAuthors) {
                    _authors = xslfAuthors;
                } else if (p instanceof XSLFPresentationProperties xslfPresentationProperties) {
                    _presentationProperties = xslfPresentationProperties;
                } else if (p instanceof XSLFViewProperties xslfViewProperties) {
                    _viewProperties = xslfViewProperties;
                } else if (p instanceof XSLFHandoutMaster xslfHandoutMaster) {
                    _handoutMaster = xslfHandoutMaster;
                }
            }

            _charts.clear();
            _charts.addAll(chartMap.values());

            // A master or slide is in the presentation once. Further entries for one that is
            // already listed are taken out of the lists, which keeps the entries in step with
            // the masters and slides here.
            final List<XmlObject> repeated = new ArrayList<>();

            _masters.clear();
            if (_presentation.isSetSldMasterIdLst()) {
                final Set<XSLFSlideMaster> listed = Collections.newSetFromMap(new IdentityHashMap<>());
                for (CTSlideMasterIdListEntry id : _presentation.getSldMasterIdLst().getSldMasterIdArray()) {
                    XSLFSlideMaster master = masterMap.get(id.getId2());
                    if (master == null || listed.add(master)) {
                        _masters.add(master);
                    } else {
                        repeated.add(id);
                    }
                }
            }

            _slides.clear();
            if (_presentation.isSetSldIdLst()) {
                final Set<XSLFSlide> listed = Collections.newSetFromMap(new IdentityHashMap<>());
                for (CTSlideIdListEntry id : _presentation.getSldIdLst().getSldIdArray()) {
                    XSLFSlide sh = shIdMap.get(id.getId2());
                    if (sh == null) {
                        LOG.atWarn().log("Slide with r:id {} was defined, but didn't exist in package, skipping", box(id.getId()));
                    } else if (listed.add(sh)) {
                        _slides.add(sh);
                    } else {
                        repeated.add(id);
                    }
                }
            }

            if (!repeated.isEmpty()) {
                LOG.atWarn().log("{} entries for masters or slides that were already listed are left out", box(repeated.size()));
                for (XmlObject entry : repeated) {
                    try (XmlCursor cursor = entry.newCursor()) {
                        cursor.removeXml();
                    }
                }
            }
        } catch (POIException e) {
            throw new IOException(e);
        } catch (XmlException e) {
            throw new POIXMLException(e);
        }
    }

    @Override
    protected void commit() throws IOException {
        PackagePart part = getPackagePart();
        try (OutputStream out = part.getOutputStream()) {
            _presentation.save(out, DEFAULT_XML_OPTIONS);
        }
    }

    /**
     * Get the document's embedded files.
     */
    @Override
    public List<PackagePart> getAllEmbeddedParts() {
        return Collections.unmodifiableList(
                getPackage().getPartsByName(GET_ALL_EMBEDDED_PARTS_PATTERN)
        );
    }

    @Override
    public List<XSLFPictureData> getPictureData() {
        // removing a slide or shape can remove image parts from the package, and the list
        // holds its own instances, so drop the entries by part rather than by instance
        _pictures.removeIf(p -> !getPackage().containPart(p.getPackagePart().getPartName()));
        if (_pictures.isEmpty()) {
            getPackage().getPartsByName(GET_PICTURE_DATA_PATTERN).forEach(part -> {
                XSLFPictureData pd = new XSLFPictureData(part);
                pd.setIndex(_pictures.size());
                _pictures.add(pd);
            });
        }
        return Collections.unmodifiableList(_pictures);
    }

    /**
     * Create a slide and initialize it from the specified layout.
     *
     * @param layout The layout to use for the new slide.
     * @return created slide
     */
    public XSLFSlide createSlide(XSLFSlideLayout layout) {
        CTSlideIdList slideList = _presentation.isSetSldIdLst()
                ? _presentation.getSldIdLst() : _presentation.addNewSldIdLst();

        OptionalLong maxId = Stream.of(slideList.getSldIdArray())
                .mapToLong(CTSlideIdListEntry::getId).max();

        final XSLFRelation relationType = XSLFRelation.SLIDE;
        final int slideNumber = MathUtil.safeDoubleToInt(Math.max(maxId.orElse(0),255)+1);
        final int cnt = findNextAvailableFileNameIndex(relationType);

        RelationPart rp = createRelationship
                (relationType, XSLFFactory.getInstance(), cnt, false);
        XSLFSlide slide = rp.getDocumentPart();

        CTSlideIdListEntry slideId = slideList.addNewSldId();
        slideId.setId(slideNumber);
        slideId.setId2(rp.getRelationship().getId());

        layout.copyLayout(slide);
        slide.getPackagePart().clearRelationships();
        slide.addRelation(null, XSLFRelation.SLIDE_LAYOUT, layout);

        _slides.add(slide);
        // the new slide is the last of the presentation, so it is in the last section if there are any
        List<XSLFSection> sections = getSections();
        if (!sections.isEmpty()) {
            sections.get(sections.size() - 1).addSlide(slide);
        }
        return slide;
    }

    int findNextAvailableFileNameIndex(XSLFRelation relationType) {
        // Bug 55791: We also need to check that the resulting file name is not already taken
        // this can happen when removing/adding slides, notes or charts
        try {
            return getPackage().getUnusedPartIndex(relationType.getDefaultFileName());
        } catch (InvalidFormatException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Create a blank slide using the default (first) master.
     */
    @Override
    public XSLFSlide createSlide() {
        XSLFSlideMaster sm = _masters.get(0);
        XSLFSlideLayout layout = sm.getLayout(SlideLayout.BLANK);
        if (layout == null) {
            LOG.atWarn().log("Blank layout was not found - defaulting to first slide layout in master");
            XSLFSlideLayout[] sl = sm.getSlideLayouts();
            if (sl.length == 0) {
                throw new POIXMLException("SlideMaster must contain a SlideLayout.");
            }
            layout = sl[0];
        }

        return createSlide(layout);
    }

    /**
     * Create a blank chart on the given slide.
     */
    public XSLFChart createChart(XSLFSlide slide) {
        XSLFChart chart = createChart();
        slide.addRelation(null, XSLFRelation.CHART, chart);
        return chart;
    }

    /**
     * This method is used to create template for chart XML.
     * @return Xslf chart object
     * @since 4.1.0
     */
    public XSLFChart createChart() {
        int chartIdx = findNextAvailableFileNameIndex(XSLFRelation.CHART);
        XSLFChart chart = createRelationship(XSLFRelation.CHART, XSLFFactory.getInstance(), chartIdx, true).getDocumentPart();
        chart.setChartIndex(chartIdx);
        _charts.add(chart);
        return chart;
    }
    /**
     * Return notes slide for the specified slide or create new if it does not exist yet.
     */
    public XSLFNotes getNotesSlide(XSLFSlide slide) {

        XSLFNotes notesSlide = slide.getNotes();
        if (notesSlide == null) {
            notesSlide = createNotesSlide(slide);
        }

        return notesSlide;
    }

    /**
     * Create a blank notes slide.
     */
    private XSLFNotes createNotesSlide(XSLFSlide slide) {

        if (_notesMaster == null) {
            createNotesMaster();
        }

        XSLFRelation relationType = XSLFRelation.NOTES;
        int slideIndex = findNextAvailableFileNameIndex(relationType);

        // add notes slide to presentation
        XSLFNotes notesSlide = (XSLFNotes) createRelationship
                (relationType, XSLFFactory.getInstance(), slideIndex);
        // link slide and notes slide with each other
        slide.addRelation(null, relationType, notesSlide);
        notesSlide.addRelation(null, XSLFRelation.NOTES_MASTER, _notesMaster);
        notesSlide.addRelation(null, XSLFRelation.SLIDE, slide);

        notesSlide.importContent(_notesMaster);

        return notesSlide;
    }

    /**
     * Create a notes master.
     */
    public void createNotesMaster() {
        RelationPart rp = createRelationship
                (XSLFRelation.NOTES_MASTER, XSLFFactory.getInstance(), 1, false);
        _notesMaster = rp.getDocumentPart();

        CTNotesMasterIdList notesMasterIdList = _presentation.addNewNotesMasterIdLst();
        CTNotesMasterIdListEntry notesMasterId = notesMasterIdList.addNewNotesMasterId();
        notesMasterId.setId(rp.getRelationship().getId());

        // a number that no theme part has: the themes of the slide masters are not
        // relationships of the presentation
        int themeIndex = findNextAvailableFileNameIndex(XSLFRelation.THEME);

        XSLFTheme theme = (XSLFTheme) createRelationship
                (XSLFRelation.THEME, XSLFFactory.getInstance(), themeIndex);
        theme.importTheme(getSlides().get(0).getTheme());

        _notesMaster.addRelation(null, XSLFRelation.THEME, theme);
    }

    /**
     * Return the Notes Master, if there is one.
     * (May not be present if no notes exist)
     */
    public XSLFNotesMaster getNotesMaster() {
        return _notesMaster;
    }

    @Override
    public List<XSLFSlideMaster> getSlideMasters() {
        return _masters;
    }

    /**
     * Adds a copy of a slide master of another presentation to this presentation, with its
     * layouts, its theme and what they refer to, such as pictures. A master that was imported
     * before is not copied again: the copy made then is returned.
     *
     * @param src a slide master, of any presentation
     * @return the slide master of this presentation: the copy, or {@code src} itself if it is
     *         a master of this presentation
     * @throws POIXMLException if the master cannot be copied
     * @see #importSlideLayout(XSLFSlideLayout)
     * @since 6.1.0
     */
    public XSLFSlideMaster importSlideMaster(XSLFSlideMaster src) {
        if (src.getSlideShow() == this) {
            return src;
        }
        if (_imported.get(src) instanceof XSLFSlideMaster known && _masters.contains(known)) {
            return known;
        }
        XSLFSlideMaster master;
        Map<PackagePart, POIXMLDocumentPart> created = new HashMap<>();
        Map<PackagePart, PackagePart> copies = new IdentityHashMap<>();
        try {
            PackagePart copy = copyPart(src.getPackagePart(), copies);
            String relId = getPackagePart().addRelationship(copy.getPartName(), TargetMode.INTERNAL,
                    XSLFRelation.SLIDE_MASTER.getRelation()).getId();
            // reads what was added: the master, and from it the layouts, the theme and the rest
            read(XSLFFactory.getInstance(), created);
            master = (XSLFSlideMaster) getRelationById(relId);

            // the ids of masters and layouts are unique in a presentation
            long id = nextMasterOrLayoutId();
            CTSlideMasterIdListEntry entry = (_presentation.isSetSldMasterIdLst()
                    ? _presentation.getSldMasterIdLst() : _presentation.addNewSldMasterIdLst()).addNewSldMasterId();
            entry.setId(id++);
            entry.setId2(relId);

            // the xml of the sheets is that of the objects, which can have changed since they were read
            master.getXmlObject().set(src.getXmlObject());
            if (master.getXmlObject().isSetSldLayoutIdLst()) {
                for (CTSlideLayoutIdListEntry layoutId : master.getXmlObject().getSldLayoutIdLst().getSldLayoutIdArray()) {
                    layoutId.setId(id++);
                }
            }
            if (src.getTheme() != null && master.getTheme() != null) {
                master.getTheme().getXmlObject().set(src.getTheme().getXmlObject());
            }
            for (XSLFSlideLayout srcLayout : src.getSlideLayouts()) {
                if (created.get(copies.get(srcLayout.getPackagePart())) instanceof XSLFSlideLayout layout) {
                    layout.getXmlObject().set(srcLayout.getXmlObject());
                    _imported.put(srcLayout, layout);
                }
            }
        } catch (OpenXML4JException | IOException e) {
            throw new POIXMLException("The slide master cannot be imported", e);
        }
        if (!_pictures.isEmpty()) {
            // the list was made before, so it does not have the pictures that came with the master
            for (PackagePart part : copies.values()) {
                if (GET_PICTURE_DATA_PATTERN.matcher(part.getPartName().getName()).matches()) {
                    XSLFPictureData picture = new XSLFPictureData(part);
                    picture.setIndex(_pictures.size());
                    _pictures.add(picture);
                }
            }
        }
        _masters.add(master);
        _imported.put(src, master);
        return master;
    }

    /**
     * Adds a copy of a slide layout of another presentation to this presentation. A layout
     * needs its master, so the master is copied with all its layouts and its theme, see
     * {@link #importSlideMaster(XSLFSlideMaster)}. A layout that was imported before, or that
     * came with its master, is not copied again.
     *
     * @param src a slide layout, of any presentation
     * @return the slide layout of this presentation: the copy, or {@code src} itself if it is
     *         a layout of this presentation
     * @throws POIXMLException if the layout cannot be copied
     * @see #createSlide(XSLFSlideLayout)
     * @since 6.1.0
     */
    public XSLFSlideLayout importSlideLayout(XSLFSlideLayout src) {
        if (src.getSlideShow() == this) {
            return src;
        }
        XSLFSlideMaster master = importSlideMaster(src.getSlideMaster());
        if (_imported.get(src) instanceof XSLFSlideLayout layout && layout.getSlideMaster() == master) {
            return layout;
        }
        throw new POIXMLException("The slide layout " + src.getName() + " was not copied with its master");
    }

    /**
     * Removes a slide master from this presentation, with its layouts, and with the parts that
     * only they used, such as its theme and the pictures on it. If the theme of the presentation
     * was that of the master, it becomes that of the first master that is left. Slides need their layout and
     * its master, so a master can only be removed when no slide has one of its layouts, and
     * a presentation needs a master, so the only one stays.
     *
     * @param master a slide master of this presentation
     * @throws IllegalArgumentException if the master is not one of this presentation
     * @throws IllegalStateException if a slide has a layout of the master, see
     *         {@link #isUsed(XSLFSlideMaster)}, or if the master is the only one
     * @see #removeSlideLayout(XSLFSlideLayout)
     * @since 6.1.0
     */
    public void removeSlideMaster(XSLFSlideMaster master) {
        if (!_masters.contains(master)) {
            throw new IllegalArgumentException("The slide master is not one of this presentation");
        }
        if (_masters.size() == 1) {
            throw new IllegalStateException("The only slide master of a presentation cannot be removed");
        }
        List<XSLFSlideLayout> layouts = master.getAllSlideLayouts();
        for (XSLFSlideLayout layout : layouts) {
            checkUnused(layout);
        }
        String relId = getRelationId(master);
        if (_presentation.isSetSldMasterIdLst()) {
            CTSlideMasterIdList list = _presentation.getSldMasterIdLst();
            for (int i = list.sizeOfSldMasterIdArray() - 1; i >= 0; i--) {
                if (relId != null && relId.equals(list.getSldMasterIdArray(i).getId2())) {
                    list.removeSldMasterId(i);
                }
            }
        }
        _masters.remove(master);
        // the theme of the presentation is that of a master, usually the first: it is not to
        // stay as a theme that no master has
        XSLFTheme theme = master.getTheme();
        String themeRelId = theme == null ? null : getRelationId(theme);
        XSLFTheme first = _masters.get(0).getTheme();
        if (themeRelId != null && first != null) {
            removeRelation(theme, false);
            addRelation(themeRelId, XSLFRelation.THEME, first);
        }
        // a layout has a relation to its master, which would keep the master in the package
        for (XSLFSlideLayout layout : layouts) {
            layout.removeMasterRelation();
        }
        // removes the master with the parts that only it used: its layouts, and what is on them
        removeRelationAndUnusedPart(relId);
        sheetsRemoved(master, layouts);
    }

    /**
     * Removes a slide layout from this presentation and from its master, with the parts that
     * only it used, such as the pictures on it. A slide needs its layout, so a layout can only
     * be removed when no slide has it, and a master needs a layout, so the only one of a
     * master stays: to remove that one, remove the master.
     *
     * @param layout a slide layout of this presentation
     * @throws IllegalArgumentException if the layout is not one of this presentation
     * @throws IllegalStateException if a slide has the layout, see
     *         {@link #isUsed(XSLFSlideLayout)}, or if the layout is the only one of its master
     * @see #removeSlideMaster(XSLFSlideMaster)
     * @since 6.1.0
     */
    public void removeSlideLayout(XSLFSlideLayout layout) {
        XSLFSlideMaster master = null;
        for (XSLFSlideMaster each : _masters) {
            if (each.getRelationId(layout) != null) {
                master = each;
            }
        }
        if (master == null) {
            throw new IllegalArgumentException("The slide layout is not one of this presentation");
        }
        checkUnused(layout);
        if (master.getAllSlideLayouts().size() == 1) {
            throw new IllegalStateException("The only slide layout of a slide master cannot be removed");
        }
        master.removeLayout(layout);
        sheetsRemoved(layout, Collections.emptyList());
    }

    /**
     * @param layout a slide layout
     * @return whether a slide of this presentation has the layout, so that it cannot be removed
     * @see #removeSlideLayout(XSLFSlideLayout)
     * @since 6.1.0
     */
    public boolean isUsed(XSLFSlideLayout layout) {
        for (XSLFSlide slide : _slides) {
            if (slide.getRelationId(layout) != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param master a slide master
     * @return whether a slide of this presentation has a layout of the master, so that the
     *         master cannot be removed
     * @see #removeSlideMaster(XSLFSlideMaster)
     * @since 6.1.0
     */
    public boolean isUsed(XSLFSlideMaster master) {
        for (XSLFSlideLayout layout : master.getAllSlideLayouts()) {
            if (isUsed(layout)) {
                return true;
            }
        }
        return false;
    }

    private void checkUnused(XSLFSlideLayout layout) {
        if (isUsed(layout)) {
            throw new IllegalStateException("The slide layout " + layout.getName()
                    + " is the layout of a slide, so it cannot be removed");
        }
    }

    /**
     * Forgets what the presentation knows of a master or a layout that was removed, and of the
     * parts that went with it
     */
    private void sheetsRemoved(XSLFSheet sheet, List<? extends XSLFSheet> others) {
        // if it was a copy, another copy is to be made when it is imported again
        _imported.values().removeIf(copy -> copy == sheet || others.contains(copy));
        _pictures.removeIf(p -> !getPackage().containPart(p.getPackagePart().getPartName()));
        _charts.removeIf(c -> !getPackage().containPart(c.getPackagePart().getPartName()));
    }

    /**
     * Adds a copy of a slide to the end of this presentation, with the layout of the slide.
     * If the slide is of another presentation, its layout is copied to this presentation with
     * its master and theme, unless they were copied before, see
     * {@link #importSlideLayout(XSLFSlideLayout)}. The content of the slide is copied as
     * {@link XSLFSlide#importContent(XSLFSheet)} copies it.
     * <p>
     * The copy is not made to fit the page size of this presentation, if that is another than
     * the one of the presentation of the slide.
     *
     * @param src a slide, of this or another presentation
     * @return the new slide
     * @throws POIXMLException if the layout of the slide cannot be copied
     * @since 6.1.0
     */
    public XSLFSlide importSlide(XSLFSlide src) {
        XSLFSlideLayout layout = src.getSlideLayout();
        XSLFSlide slide = layout == null ? createSlide() : createSlide(importSlideLayout(layout));
        slide.importContent(src);
        return slide;
    }

    /**
     * To be called when a slide of this presentation gets the content of a slide of another
     * presentation: the links to that slide of content that was copied before become links
     * to the copy, and so do those of content that is copied after.
     */
    void slideImported(XSLFSlide src, XSLFSlide copy) {
        // the slide is no longer a copy of the slide it had the content of before
        _imported.values().removeIf(sheet -> sheet == copy);
        _imported.put(src, copy);
        List<PendingSlideLink> links = _pendingSlideLinks.remove(src);
        if (links != null) {
            for (PendingSlideLink link : links) {
                link.sheet.resolveSlideLink(link.relId, copy);
            }
        }
    }

    /**
     * @return the slide of this presentation that last got the content of a slide of another
     *         presentation, or {@code null} if there is none
     */
    XSLFSlide getImportedSlide(XSLFSlide src) {
        return _imported.get(src) instanceof XSLFSlide copy && _slides.contains(copy) ? copy : null;
    }

    /**
     * Remembers a link of copied content to a slide of another presentation that was not
     * copied to this presentation yet
     */
    void addPendingSlideLink(XSLFSlide target, XSLFSheet sheet, String relId) {
        _pendingSlideLinks.computeIfAbsent(target, t -> new ArrayList<>()).add(new PendingSlideLink(sheet, relId));
    }

    /**
     * @return the ids of the relationships of a sheet for links to slides that were not copied,
     *         which are forgotten
     */
    List<String> removePendingSlideLinks(XSLFSheet sheet) {
        List<String> relIds = new ArrayList<>();
        for (List<PendingSlideLink> links : _pendingSlideLinks.values()) {
            for (Iterator<PendingSlideLink> it = links.iterator(); it.hasNext();) {
                PendingSlideLink link = it.next();
                if (link.sheet == sheet) {
                    relIds.add(link.relId);
                    it.remove();
                }
            }
        }
        return relIds;
    }

    private record PendingSlideLink(XSLFSheet sheet, String relId) {
    }

    /**
     * @return an id that no slide master or slide layout of the presentation has, and that
     *         has none above it
     */
    private long nextMasterOrLayoutId() {
        // these ids are above those of slides
        long max = 0x80000000L - 1;
        if (_presentation.isSetSldMasterIdLst()) {
            for (CTSlideMasterIdListEntry entry : _presentation.getSldMasterIdLst().getSldMasterIdArray()) {
                if (entry.isSetId()) {
                    max = Math.max(max, entry.getId());
                }
            }
        }
        for (XSLFSlideMaster master : _masters) {
            if (master.getXmlObject().isSetSldLayoutIdLst()) {
                for (CTSlideLayoutIdListEntry entry : master.getXmlObject().getSldLayoutIdLst().getSldLayoutIdArray()) {
                    if (entry.isSetId()) {
                        max = Math.max(max, entry.getId());
                    }
                }
            }
        }
        return max + 1;
    }

    /**
     * Copies a part of another package to the package of this presentation as it is, under a
     * name that is free, with the parts it refers to: for a slide master, its layouts and its
     * theme, and their pictures and other parts.
     *
     * @param copies the copies made, by the part they are a copy of
     */
    private PackagePart copyPart(PackagePart part, Map<PackagePart, PackagePart> copies)
            throws InvalidFormatException, IOException {
        PackagePart copy = copies.get(part);
        if (copy != null) {
            return copy;
        }
        OPCPackage pkg = getPackage();
        copy = pkg.createPart(XSLFRelationImporter.freeName(pkg, part.getPartName()), part.getContentType());
        copies.put(part, copy);
        try (InputStream is = part.getInputStream(); OutputStream os = copy.getOutputStream()) {
            IOUtils.copy(is, os);
        }
        for (PackageRelationship rel : part.getRelationships()) {
            // the ids are kept, as the content of the part has them
            if (rel.getTargetMode() == TargetMode.EXTERNAL) {
                copy.addExternalRelationship(rel.getTargetURI().toString(), rel.getRelationshipType(), rel.getId());
                continue;
            }
            PackagePart target = part.getRelatedPart(rel);
            String type = target.getContentType();
            if (type.contains(".presentationml.") && !type.equals(XSLFRelation.SLIDE_MASTER.getContentType())
                    && !type.equals(XSLFRelation.SLIDE_LAYOUT.getContentType())
                    && !type.equals(XSLFRelation.TAGS.getContentType())) {
                // such as a slide that a shape of a layout links to, which is not copied
                LOG.atWarn().log("The relationship {} of {} to {} is not copied", rel.getId(), part.getPartName(),
                        target.getPartName());
                continue;
            }
            copy.addRelationship(copyPart(target, copies).getPartName(), TargetMode.INTERNAL,
                    rel.getRelationshipType(), rel.getId());
        }
        return copy;
    }

    /**
     * Return all the slides in the slideshow
     */
    @Override
    public List<XSLFSlide> getSlides() {
        return _slides;
    }

    /**
     * Return all the charts in the slideshow
     */
    public List<XSLFChart> getCharts() {
        return Collections.unmodifiableList(_charts);
    }

    /**
     * Helper method for sheets, called when the part of a chart was removed from the package,
     * e.g. together with the last graphic frame which showed it
     */
    void onChartRemoved(XSLFChart chart) {
        _charts.remove(chart);
    }

    /**
     * Returns the list of comment authors, if there is one.
     * Will only be present if at least one slide has comments on it.
     */
    public XSLFCommentAuthors getCommentAuthors() {
        return _commentAuthors;
    }

    /**
     * Gets the authors of the modern comments of the presentation.
     *
     * @return the authors part, or {@code null} if the presentation has none
     * @see XSLFSlide#getModernComments()
     * @since 6.1.0
     */
    public XSLFAuthors getAuthors() {
        return _authors;
    }

    /**
     * Whether the presentation has a password that is asked for before it can be changed
     * ({@code p:modifyVerifier}). The presentation is not encrypted by it, and Apache POI opens
     * and changes it without the password. The hash of the password is in
     * {@link #getCTPresentation()}.
     *
     * @return whether the presentation has a hash of a password to modify it
     * @since 6.1.0
     */
    public boolean hasModifyVerifier() {
        return _presentation.isSetModifyVerifier();
    }

    /**
     * Gets the sections of the presentation: the named groups its slides are in, as PowerPoint
     * 2010 and later show in the slide list ({@code p14:sectionLst}).
     *
     * @return the sections in the order of the presentation, not modifiable, empty if the
     *         presentation has none
     * @see XSLFSlide#getSection()
     * @since 6.1.0
     */
    public List<XSLFSection> getSections() {
        CTSectionList sectionList = _presentation.isSetExtLst()
                ? POIXMLExtensionLists.find(_presentation.getExtLst(), CTSectionList.class) : null;
        if (sectionList == null) {
            return Collections.emptyList();
        }
        List<XSLFSection> sections = new ArrayList<>();
        for (CTSection section : sectionList.getSectionArray()) {
            sections.add(new XSLFSection(section, this));
        }
        return Collections.unmodifiableList(sections);
    }

    /**
     * Removes the section zooms to a section, and its entry in summary zooms
     */
    private void removeZoomsToSection(String sectionId) {
        if (sectionId != null) {
            for (XSLFSlide slide : _slides) {
                slide.removeZooms(SECTION_ZOOM_NS, "sectionZmObj", "sectionId", sectionId);
                slide.removeZooms(SUMMARY_ZOOM_NS, "summaryZmObj", "sectionId", sectionId);
            }
        }
    }

    /**
     * Gets the custom shows of the presentation: named lists of its slides that can be
     * presented in place of the whole presentation.
     *
     * @return the custom shows, not modifiable, empty if the presentation has none
     * @since 6.1.0
     */
    public List<XSLFCustomShow> getCustomShows() {
        if (!_presentation.isSetCustShowLst()) {
            return Collections.emptyList();
        }
        List<XSLFCustomShow> shows = new ArrayList<>();
        for (CTCustomShow show : _presentation.getCustShowLst().getCustShowArray()) {
            shows.add(new XSLFCustomShow(show, this));
        }
        return Collections.unmodifiableList(shows);
    }

    /**
     * Adds a custom show, which has no slides: see {@link XSLFCustomShow#addSlide(XSLFSlide)}.
     *
     * @param name the name of the custom show
     * @return the new custom show
     * @see XSLFPresentationProperties#setCustomShow(XSLFCustomShow)
     * @since 6.1.0
     */
    public XSLFCustomShow createCustomShow(String name) {
        if (name == null) {
            throw new IllegalArgumentException("name must not be null");
        }
        CTCustomShowList list = _presentation.isSetCustShowLst()
                ? _presentation.getCustShowLst() : _presentation.addNewCustShowLst();
        long id = 0;
        for (CTCustomShow show : list.getCustShowArray()) {
            id = Math.max(id, show.getId() + 1);
        }
        CTCustomShow show = list.addNewCustShow();
        show.setName(name);
        show.setId(id);
        show.addNewSldLst();
        return new XSLFCustomShow(show, this);
    }

    /**
     * Removes a custom show. If it is the one the presentation is set up to show, the
     * presentation shows all of its slides again.
     *
     * @param customShow a custom show of this presentation
     * @return whether the presentation had the custom show
     * @since 6.1.0
     */
    public boolean removeCustomShow(XSLFCustomShow customShow) {
        if (customShow == null || !_presentation.isSetCustShowLst()) {
            return false;
        }
        CTCustomShowList list = _presentation.getCustShowLst();
        for (int i = 0; i < list.sizeOfCustShowArray(); i++) {
            // XMLBeans has one object for an element
            if (list.getCustShowArray(i) == customShow.getCTCustomShow()) {
                long id = customShow.getId();
                list.removeCustShow(i);
                if (list.sizeOfCustShowArray() == 0) {
                    _presentation.unsetCustShowLst();
                }
                if (_presentationProperties != null) {
                    Long shown = _presentationProperties.getCustomShowId();
                    if (shown != null && shown == id) {
                        _presentationProperties.setCustomShow(null);
                    }
                }
                return true;
            }
        }
        return false;
    }

    /**
     * Adds a section after the sections of the presentation. It has no slides: see
     * {@link XSLFSection#addSlide(XSLFSlide)}. PowerPoint expects every slide of a presentation
     * that has sections to be in one of them.
     *
     * @param name the name of the section
     * @return the new section
     * @since 6.1.0
     */
    public XSLFSection createSection(String name) {
        CTExtensionList extLst = _presentation.isSetExtLst() ? _presentation.getExtLst() : _presentation.addNewExtLst();
        CTSectionList sectionList = POIXMLExtensionLists.find(extLst, CTSectionList.class);
        if (sectionList == null) {
            sectionList = POIXMLExtensionLists.add(extLst, SECTIONS_URI, SECTION_LIST, CTSectionList.class);
        }
        CTSection section = sectionList.addNewSection();
        section.setName(name);
        section.setId("{" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT) + "}");
        section.addNewSldIdLst();
        return new XSLFSection(section, this);
    }

    /**
     * Removes a section, with the section zooms to it and its entry in summary zooms. Its
     * slides stay in the presentation: they become the last slides of
     * the section before it, or the first of the section after it if it is the first section.
     * Removing the only section leaves the presentation without sections.
     *
     * @param section a section of this presentation
     * @return whether the presentation had the section
     * @since 6.1.0
     */
    public boolean removeSection(XSLFSection section) {
        CTSectionList sectionList = _presentation.isSetExtLst()
                ? POIXMLExtensionLists.find(_presentation.getExtLst(), CTSectionList.class) : null;
        if (sectionList == null || section == null) {
            return false;
        }
        CTSection[] sections = sectionList.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            // XMLBeans has one object for an element
            if (sections[i] != section.getCTSection()) {
                continue;
            }
            removeZoomsToSection(sections[i].getId());
            if (sections.length == 1) {
                POIXMLExtensionLists.remove(_presentation.getExtLst(), CTSectionList.class);
                return true;
            }
            CTSectionSlideIdListEntry[] moved = sections[i].getSldIdLst() == null
                    ? new CTSectionSlideIdListEntry[0] : sections[i].getSldIdLst().getSldIdArray();
            CTSection target = sections[i == 0 ? 1 : i - 1];
            CTSectionSlideIdList list = target.getSldIdLst() == null ? target.addNewSldIdLst() : target.getSldIdLst();
            for (int j = 0; j < moved.length; j++) {
                (i == 0 ? list.insertNewSldId(j) : list.addNewSldId()).setId(moved[j].getId());
            }
            sectionList.removeSection(i);
            return true;
        }
        return false;
    }

    /**
     * Removes the password that is asked for before the presentation can be changed
     * ({@code p:modifyVerifier}).
     *
     * @return whether the presentation had one
     * @see #hasModifyVerifier()
     * @since 6.1.0
     */
    public boolean removeModifyVerifier() {
        if (!_presentation.isSetModifyVerifier()) {
            return false;
        }
        _presentation.unsetModifyVerifier();
        return true;
    }

    /**
     * Gets the tags part of the presentation itself, adding one if the presentation has none.
     *
     * @return the tags part
     * @see XSLFTags#setTag(String, String)
     * @since 6.1.0
     */
    public XSLFTags createTags() {
        CTCustomerDataList custDataLst = _presentation.isSetCustDataLst()
                ? _presentation.getCustDataLst() : null;
        if (custDataLst != null && custDataLst.isSetTags()
                && getRelationById(custDataLst.getTags().getId()) instanceof XSLFTags tags) {
            return tags;
        }
        RelationPart rp = createRelationship(XSLFRelation.TAGS, XSLFFactory.getInstance(),
                findNextAvailableFileNameIndex(XSLFRelation.TAGS), false);
        if (custDataLst == null) {
            custDataLst = _presentation.addNewCustDataLst();
        }
        (custDataLst.isSetTags() ? custDataLst.getTags() : custDataLst.addNewTags())
                .setId(rp.getRelationship().getId());
        return rp.getDocumentPart();
    }

    /**
     * Gets the comment authors part of the presentation, adding one if the presentation has none.
     */
    XSLFCommentAuthors createCommentAuthors() {
        if (_commentAuthors == null) {
            _commentAuthors = (XSLFCommentAuthors) createRelationship(
                    XSLFRelation.COMMENT_AUTHORS, XSLFFactory.getInstance());
        }
        return _commentAuthors;
    }

    /**
     * Gets the part with the authors of modern comments, adding one if the presentation has none.
     */
    XSLFAuthors createAuthors() {
        if (_authors == null) {
            _authors = (XSLFAuthors) createRelationship(XSLFRelation.AUTHORS, XSLFFactory.getInstance());
        }
        return _authors;
    }

    /**
     * @return the id the presentation has for a slide ({@code p:sldId/@id}), or {@code null}
     *         if the slide is not one of this presentation
     */
    Long getSlideId(XSLFSlide slide) {
        String relId = slide == null || !_slides.contains(slide) ? null : getRelationId(slide);
        if (relId != null && _presentation.isSetSldIdLst()) {
            for (CTSlideIdListEntry entry : _presentation.getSldIdLst().getSldIdArray()) {
                if (relId.equals(entry.getId2())) {
                    return entry.getId();
                }
            }
        }
        return null;
    }

    /**
     * @return the slide the presentation has under an id ({@code p:sldId/@id}), or
     *         {@code null} if there is none
     */
    XSLFSlide getSlideById(long slideId) {
        if (_presentation.isSetSldIdLst()) {
            for (CTSlideIdListEntry entry : _presentation.getSldIdLst().getSldIdArray()) {
                if (entry.getId() == slideId) {
                    for (XSLFSlide slide : _slides) {
                        if (entry.getId2().equals(getRelationId(slide))) {
                            return slide;
                        }
                    }
                }
            }
        }
        return null;
    }

    /**
     * Gets the presentation properties part of the presentation, which has the settings of
     * the slide show.
     *
     * @return the part, or {@code null} if the presentation has none
     * @since 6.1.0
     */
    public XSLFPresentationProperties getPresentationProperties() {
        return _presentationProperties;
    }

    /**
     * Gets the view properties part of the presentation, which has how the presentation was
     * last looked at in the application.
     *
     * @return the part, or {@code null} if the presentation has none
     * @since 6.1.0
     */
    public XSLFViewProperties getViewProperties() {
        return _viewProperties;
    }

    /**
     * Gets the handout master of the presentation.
     *
     * @return the handout master, or {@code null} if the presentation has none
     * @since 6.1.0
     */
    public XSLFHandoutMaster getHandoutMaster() {
        return _handoutMaster;
    }

    /**
     * Gets the tags parts of the presentation itself: the data add-ins and other programs
     * have attached to it. The tags of a slide are in {@link XSLFSheet#getTagsParts()}.
     *
     * @return the tags parts, not modifiable, empty if the presentation has none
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

    /**
     * @param newIndex 0-based index of the slide
     */
    public void setSlideOrder(XSLFSlide slide, int newIndex) {
        if (newIndex < 0 || newIndex >= _slides.size()) {
            throw new IllegalArgumentException("Slide index (" + newIndex + ") is out of range (0.."
                    + (_slides.size() - 1) + ")");
        }
        int oldIndex = _slides.indexOf(slide);
        if (oldIndex == -1) {
            throw new IllegalArgumentException("Slide not found");
        }
        if (oldIndex == newIndex) {
            return;
        }
        // the slide whose place it takes, and whose section it joins
        XSLFSlide displaced = _slides.get(newIndex);
        moveSlide(oldIndex, newIndex);

        Long slideId = getSlideId(slide);
        Long displacedId = getSlideId(displaced);
        if (slideId != null && displacedId != null) {
            for (XSLFSection section : getSections()) {
                if (section.hasSlideId(displacedId)) {
                    for (XSLFSection other : getSections()) {
                        other.removeSlideId(slideId);
                    }
                    section.insertSlideId(slideId, displacedId, oldIndex < newIndex);
                    break;
                }
            }
        }
    }

    /**
     * Moves a slide in the slides of the presentation, leaving the sections as they are
     */
    void moveSlide(int oldIndex, int newIndex) {
        if (oldIndex == newIndex) {
            return;
        }
        // fix the usermodel container
        _slides.add(newIndex, _slides.remove(oldIndex));

        // fix ordering in the low-level xml
        CTSlideIdList sldIdLst = _presentation.getSldIdLst();
        CTSlideIdListEntry[] entries = sldIdLst.getSldIdArray();
        CTSlideIdListEntry oldEntry = entries[oldIndex];
        if (oldIndex < newIndex) {
            System.arraycopy(entries, oldIndex + 1, entries, oldIndex, newIndex - oldIndex);
        } else {
            System.arraycopy(entries, newIndex, entries, newIndex + 1, oldIndex - newIndex);
        }
        entries[newIndex] = oldEntry;
        sldIdLst.setSldIdArray(entries);
    }

    /**
     * Remove a slide from this presentation, with what the presentation has about it: its
     * entry in the section it is in and in custom shows, the links that other slides have
     * to it, whose text and shapes stay, and the slide zooms to it on other slides. A range of
     * slides to present stays on the slides it was on. The parts
     * that only the slide used, such as its notes and comments, are removed with it.
     *
     * @param index The slide number to remove.
     * @return The slide that was removed.
     *
     * @throws IllegalStateException a number of runtime exceptions can be thrown, especially if there are problems with the
     * input format
     */
    public XSLFSlide removeSlide(int index) {
        XSLFSlide slide = _slides.get(index);
        Long slideId = getSlideId(slide);
        _slides.remove(index);
        removeSlideReferences(getRelationId(slide), index);
        if (_presentationProperties != null) {
            // a range of slides to present is of slide numbers
            _presentationProperties.slideRemoved(index + 1);
        }
        for (POIXMLDocumentPart p : slide.getRelations()) {
            if (p instanceof XSLFChart chart) {
                slide.removeChartRelation(chart);
                _charts.remove(chart);
            } else if (p instanceof XSLFSlideLayout layout) {
                slide.removeLayoutRelation(layout);
            } else if (p instanceof XSLFNotes) {
                XSLFNotes notes = slide.removeNotes(_notesMaster);
                removeRelation(notes);
            } else if (p instanceof XSLFPictureData picture) {
                removePictureRelations(slide, picture);
                _pictures.remove(picture);
            }
        }
        // a link to the slide from another sheet would keep the slide in the package
        for (XSLFSlide other : _slides) {
            other.removeLinksTo(slide);
            // after the links, as what is shown in place of a zoom by applications that do not
            // know zooms is a picture with a link to the slide
            if (slideId != null) {
                other.removeZooms(SLIDE_ZOOM_NS, "sldZmObj", "sldId", slideId.toString());
            }
        }
        for (XSLFSlideMaster master : _masters) {
            if (master != null) {
                master.removeLinksTo(slide);
                for (XSLFSlideLayout layout : master.getSlideLayouts()) {
                    layout.removeLinksTo(slide);
                }
            }
        }
        // removing the slide also removes the parts which only it used,
        // so the relations above need to be handled first
        removeRelation(slide);
        return slide;
    }

    /**
     * Removes what the presentation part has about a slide: its entry in the slide list, in
     * custom shows and in the sections.
     *
     * @param relId the id of the relationship of the presentation to the slide
     * @param index the index the slide had in the slides of the presentation
     */
    private void removeSlideReferences(String relId, int index) {
        CTSlideIdList sldIdLst = _presentation.getSldIdLst();
        // the slide list can have entries that have no slide, so the index of the slide is not
        // always that of its entry
        int entry = -1;
        if (relId != null) {
            for (int i = 0; i < sldIdLst.sizeOfSldIdArray(); i++) {
                if (relId.equals(sldIdLst.getSldIdArray(i).getId2())) {
                    entry = i;
                    break;
                }
            }
        }
        if (entry == -1) {
            sldIdLst.removeSldId(index);
            return;
        }
        long slideId = sldIdLst.getSldIdArray(entry).getId();
        sldIdLst.removeSldId(entry);

        // PowerPoint repairs a presentation that has a custom show with a slide that is not there
        for (XSLFCustomShow show : getCustomShows()) {
            show.removeRelationId(relId);
        }

        CTSectionList sectionList = _presentation.isSetExtLst()
                ? POIXMLExtensionLists.find(_presentation.getExtLst(), CTSectionList.class) : null;
        if (sectionList != null) {
            for (CTSection section : sectionList.getSectionArray()) {
                CTSectionSlideIdList inSection = section.getSldIdLst();
                for (int i = inSection == null ? -1 : inSection.sizeOfSldIdArray() - 1; i >= 0; i--) {
                    if (inSection.getSldIdArray(i).getId() == slideId) {
                        inSection.removeSldId(i);
                    }
                }
            }
        }
    }

    private void removePictureRelations(XSLFSlide slide, XSLFPictureData picture) {
        removePictureRelations(slide, slide, picture);
    }

    private void removePictureRelations(XSLFSlide slide, XSLFShapeContainer container, XSLFPictureData picture) {
        for (XSLFShape shape : container.getShapes()) {
            // Find either group shapes (and recurse) ...
            if (shape instanceof XSLFGroupShape group) {
                removePictureRelations(slide, group, picture);
            }
            // ... or the picture shape with this picture data and remove its relation to the picture data.
            if (shape instanceof XSLFPictureShape pic) {
                if (pic.getPictureData() == picture) {
                    slide.removePictureRelation(pic);
                }
            }
        }
    }

    @Override
    public Dimension getPageSize() {
        CTSlideSize sz = _presentation.getSldSz();
        int cx = sz.getCx();
        int cy = sz.getCy();
        return new Dimension(MathUtil.safeDoubleToInt(Units.toPoints(cx)), MathUtil.safeDoubleToInt(Units.toPoints(cy)));
    }

    @Override
    public void setPageSize(Dimension pgSize) {
        CTSlideSize sz = CTSlideSize.Factory.newInstance();
        sz.setCx(Units.toEMU(pgSize.getWidth()));
        sz.setCy(Units.toEMU(pgSize.getHeight()));
        _presentation.setSldSz(sz);
    }


    @Internal
    public CTPresentation getCTPresentation() {
        return _presentation;
    }

    /**
     * Adds a picture to the workbook.
     *
     * @param pictureData The bytes of the picture
     * @param format      The format of the picture.
     * @return the picture data
     */
    @Override
    public XSLFPictureData addPicture(byte[] pictureData, PictureType format) {
        XSLFPictureData img = findPictureData(pictureData);
        if (img != null) {
            return img;
        }


        XSLFRelation relType = XSLFPictureData.getRelationForType(format);
        if (relType == null) {
            throw new IllegalArgumentException("Picture type " + format + " is not supported.");
        }

        int imageNumber;
        try {
            imageNumber = getPackage().getUnusedPartIndex("/ppt/media/image#\\..+");
        } catch (InvalidFormatException e) {
            imageNumber = _pictures.size() + 1;
        }

        img = createRelationship(relType, XSLFFactory.getInstance(), imageNumber, true).getDocumentPart();
        img.setIndex(_pictures.size());
        _pictures.add(img);

        try (OutputStream out = img.getPackagePart().getOutputStream()) {
            out.write(pictureData);
        } catch (IOException e) {
            throw new POIXMLException(e);
        }

        return img;
    }


    /**
     * Adds a picture to the slideshow.
     *
     * @param is     The stream to read image from
     * @param format The format of the picture
     * @return the picture data
     * @since 3.15 beta 2
     */
    @Override
    public XSLFPictureData addPicture(InputStream is, PictureType format) throws IOException {
        return addPicture(IOUtils.toByteArrayWithMaxLength(is, XSLFPictureData.getMaxImageSize()), format);
    }


    /**
     * Adds a picture to the presentation.
     *
     * @param pict   The file containing the image to add
     * @param format The format of the picture.
     * @return the picture data
     * @since 3.15 beta 2
     */
    @Override
    public XSLFPictureData addPicture(File pict, PictureType format) throws IOException {
        byte[] data = IOUtils.safelyAllocate(pict.length(), MAX_RECORD_LENGTH,
            "XMLSlideShow.setMaxRecordLength()");
        try (InputStream is = Files.newInputStream(pict.toPath())) {
            IOUtils.readFully(is, data);
        }
        return addPicture(data, format);
    }


    /**
     * check if a picture with this picture data already exists in this presentation
     *
     * @param pictureData The picture data to find in the SlideShow
     * @return {@code null} if picture data is not found in this slideshow
     * @since 3.15 beta 2
     */
    @Override
    public XSLFPictureData findPictureData(byte[] pictureData) {
        long checksum = IOUtils.calculateChecksum(pictureData);
        for (XSLFPictureData pic : getPictureData()) {
            if (pic.hasData(pictureData, checksum)) {
                return pic;
            }
        }
        return null;
    }


    /**
     * Scan the master slides for the first slide layout with the given name.
     *
     * @param name The layout name (case-insensitive). Cannot be null.
     * @return the first layout found or null on failure
     */
    public XSLFSlideLayout findLayout(String name) {
        for (XSLFSlideMaster master : getSlideMasters()) {
            XSLFSlideLayout layout = master.getLayout(name);
            if (layout != null) {
                return layout;
            }
        }
        return null;
    }


    public XSLFTableStyles getTableStyles() {
        return _tableStyles;
    }

    /**
     * This method is not yet supported.
     *
     * @throws UnsupportedOperationException this method is not yet supported
     */
    @Override
    @NotImplemented
    @SuppressWarnings("RedundantThrows")
    public MasterSheet<XSLFShape, XSLFTextParagraph> createMasterSheet() throws IOException {
        // TODO: implement!
        throw new UnsupportedOperationException();
    }

    @Override
    public POIXMLPropertiesTextExtractor getMetadataTextExtractor() {
        return new POIXMLPropertiesTextExtractor(this);
    }

    @Override
    public Object getPersistDocument() {
        return this;
    }

    @Override
    public XSLFFontInfo addFont(InputStream fontStream) throws IOException {
        return XSLFFontInfo.addFontToSlideShow(this, fontStream);
    }

    @Override
    public List<XSLFFontInfo> getFonts() {
        return XSLFFontInfo.getFonts(this);
    }

    /**
     * Import a picture data from a document part.
     *
     * @param blipId        the ID of the package relationship to retrieve
     * @param parent        the parent document part containing the data to import
     * @param target        the target document part to import the data to
     * @return              the ID of the created relationship
     */
    String importBlip(String blipId, POIXMLDocumentPart parent, POIXMLDocumentPart target) {
        OPCPackage targetPackage = target.getPackagePart().getPackage();
        if (targetPackage != getPackage()) {
            throw new IllegalStateException("the target document part is not a child of this package");
        }
        final POIXMLDocumentPart docPart = parent.getRelationPartById(blipId).getDocumentPart();
        XSLFPictureData parData;
        if (docPart instanceof XSLFPictureData pd) {
            parData = pd;
        } else {
            throw new IllegalStateException("cannot import blip " + blipId + " - its document part is not XSLFPictureData");
        }
        final XSLFPictureData pictureData;
        if (targetPackage == parent.getPackagePart().getPackage()) {
            // handle ref counter correct, if the parent document is the same as this
            pictureData = parData;
        } else {
            pictureData = addPicture(parData.getData(), parData.getType());
        }

        RelationPart rp = target.addRelation(null, XSLFRelation.IMAGES, pictureData);
        return rp.getRelationship().getId();
    }

    /**
     * Returns the number that shall be displayed on the first slide of the presentation.
     * Subsequent slides will be numbered sequentially from this number.
     * The default value is 1 if the property is not set in the presentation file.
     *
     * @return The starting number for the first slide (default is 1).
     * @since 6.0.0
     */
    public int getFirstSlideNumber() {
        // CTPresentation.getFirstSlideNum() returns the default value of 1
        // if the 'firstSlideNum' attribute is not set, as per OOXML standard.
        return getCTPresentation().getFirstSlideNum();
    }

    /**
     * Sets the custom number that shall be displayed on the first slide of the presentation.
     * Subsequent slides will be numbered sequentially from this number.
     *
     * The value is restricted to the range [0, 9999] as defined in the Microsoft Office
     * Implementation Information for ISO/IEC 29500 (MS-OI29500), specifically in
     * Part 1, Section 19.2.1.26, presentation (Presentation), which restricts the
     * XML Schema int datatype.
     *
     * @param num The starting number for the first slide (must be between 0 and 9999).
     * @throws IllegalArgumentException if the provided number is outside the allowed range [0, 9999].
     * @since 6.0.0
     */
    public void setFirstSlideNumber(int num) {
        // We enforce the PowerPoint application constraint (0 <= num <= 9999)
        // to ensure that a valid file, as rendered by PowerPoint, is created.
        if (num < 0 || num > 9999) {
            throw new IllegalArgumentException(
                    "First slide number must be between 0 and 9999 (inclusive), as required by MS-OI29500 (Part 1, Section 19.2.1.26).");
        }
        // Sets the attribute on the underlying CTPresentation object.
        getCTPresentation().setFirstSlideNum(num);
    }

    /**
     * Unsets the custom first slide number, reverting the numbering to the default (1).
     * This removes the 'firstSlideNum' attribute from presentation.xml.
     * @since 6.0.0
     */
    public void unsetFirstSlideNumber() {
        getCTPresentation().unsetFirstSlideNum();
    }
}
