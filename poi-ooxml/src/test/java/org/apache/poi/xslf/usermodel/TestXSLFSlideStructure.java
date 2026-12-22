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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.xml.namespace.QName;

import org.apache.poi.POIDataSamples;
import org.apache.poi.sl.usermodel.PictureData;
import org.apache.poi.xslf.XSLFTestDataSamples;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlObject;
import org.junit.jupiter.api.Test;

/**
 * Custom shows, and what keeps a presentation consistent when its slides and sections are
 * moved or removed
 */
public class TestXSLFSlideStructure {
    private static final String MC_NS = "http://schemas.openxmlformats.org/markup-compatibility/2006";
    private static final String SLIDE_ZOOM_NS = "http://schemas.microsoft.com/office/powerpoint/2016/slidezoom";
    private static final String SECTION_ZOOM_NS = "http://schemas.microsoft.com/office/powerpoint/2016/sectionzoom";
    private static final String SUMMARY_ZOOM_NS = "http://schemas.microsoft.com/office/powerpoint/2016/summaryzoom";
    private static final String NAMESPACES =
            " xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\""
            + " xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\""
            + " xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\""
            + " xmlns:p166=\"http://schemas.microsoft.com/office/powerpoint/2016/6/main\"";

    private static XMLSlideShow slides(int count) {
        XMLSlideShow ppt = new XMLSlideShow();
        for (int i = 1; i <= count; i++) {
            XSLFTextBox box = ppt.createSlide().createTextBox();
            box.setAnchor(new Rectangle(40, 40, 500, 60));
            box.setText("Slide " + i);
        }
        return ppt;
    }

    private static String title(XSLFSlide slide) {
        return ((XSLFTextShape) slide.getShapes().get(0)).getText();
    }

    private static List<String> titles(List<XSLFSlide> slides) {
        List<String> titles = new ArrayList<>();
        for (XSLFSlide slide : slides) {
            titles.add(title(slide));
        }
        return titles;
    }

    @Test
    void customShows() throws IOException {
        try (XMLSlideShow ppt = slides(4)) {
            assertEquals(Collections.emptyList(), ppt.getCustomShows());
            List<XSLFSlide> slides = ppt.getSlides();
            XSLFCustomShow brief = ppt.createCustomShow("Brief");
            assertEquals(0, brief.getId());
            assertEquals(Collections.emptyList(), brief.getSlides());
            brief.addSlide(slides.get(3));
            brief.addSlide(slides.get(0));
            // a slide can be shown more than once
            brief.addSlide(slides.get(3));
            XSLFCustomShow other = ppt.createCustomShow("Other");
            assertEquals(1, other.getId());
            // a list of a subtype of the slides
            List<XSLFSlide> pretyped = Arrays.asList(slides.get(1), slides.get(2));
            other.setSlides(pretyped);
            other.setSlides(Arrays.asList(slides.get(2), slides.get(1), slides.get(0)));
            assertTrue(other.removeSlide(slides.get(0)));
            assertFalse(other.removeSlide(slides.get(0)));
            other.setName("Other, renamed");

            try (XMLSlideShow foreign = new XMLSlideShow()) {
                XSLFSlide slide = foreign.createSlide();
                assertThrows(IllegalArgumentException.class, () -> brief.addSlide(slide));
                assertThrows(IllegalArgumentException.class,
                        () -> brief.setSlides(Arrays.asList(slides.get(1), slide)));
                assertFalse(brief.removeSlide(slide));
            }
            assertEquals(Arrays.asList("Slide 4", "Slide 1", "Slide 4"), titles(brief.getSlides()));

            assertNull(ppt.getPresentationProperties().getCustomShowId());
            ppt.getPresentationProperties().setCustomShow(other);

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                List<XSLFCustomShow> shows = pptIn.getCustomShows();
                assertEquals(2, shows.size());
                assertEquals("Brief", shows.get(0).getName());
                assertEquals(Arrays.asList("Slide 4", "Slide 1", "Slide 4"), titles(shows.get(0).getSlides()));
                assertEquals("Other, renamed", shows.get(1).getName());
                assertEquals(1, shows.get(1).getId());
                assertEquals(Arrays.asList("Slide 3", "Slide 2"), titles(shows.get(1).getSlides()));
                assertEquals(Long.valueOf(1), pptIn.getPresentationProperties().getCustomShowId());
                assertFalse(pptIn.getPresentationProperties().getCTPresentationProperties().getShowPr().isSetSldAll());

                // a slide that is removed from the presentation is not in its custom shows
                pptIn.removeSlide(3);
                assertEquals(Collections.singletonList("Slide 1"), titles(shows.get(0).getSlides()));

                // the id of a new custom show is not one that is in use
                assertTrue(pptIn.removeCustomShow(shows.get(0)));
                assertFalse(pptIn.removeCustomShow(shows.get(0)));
                assertEquals(2, pptIn.createCustomShow("Third").getId());

                // without the custom show that was to be presented, all slides are
                assertTrue(pptIn.removeCustomShow(pptIn.getCustomShows().get(0)));
                assertNull(pptIn.getPresentationProperties().getCustomShowId());
                assertTrue(pptIn.getPresentationProperties().getCTPresentationProperties().getShowPr().isSetSldAll());

                assertTrue(pptIn.removeCustomShow(pptIn.getCustomShows().get(0)));
                assertFalse(pptIn.getCTPresentation().isSetCustShowLst());
                try (XMLSlideShow pptNone = XSLFTestDataSamples.writeOutAndReadBack(pptIn)) {
                    assertEquals(Collections.emptyList(), pptNone.getCustomShows());
                    assertEquals(3, pptNone.getSlides().size());
                }
            }
        }
    }

    @Test
    void presentCustomShowOrAllSlides() throws IOException {
        try (XMLSlideShow ppt = slides(2)) {
            XSLFPresentationProperties properties = ppt.getPresentationProperties();
            // nothing to do, and nothing is added for it
            boolean hadShowPr = properties.getCTPresentationProperties().isSetShowPr();
            properties.setCustomShow(null);
            assertEquals(hadShowPr, properties.getCTPresentationProperties().isSetShowPr());

            properties.setShowType(XSLFPresentationProperties.ShowType.KIOSK);
            properties.getCTPresentationProperties().getShowPr().addNewSldRg().setSt(1);
            properties.getCTPresentationProperties().getShowPr().getSldRg().setEnd(2);
            XSLFCustomShow show = ppt.createCustomShow("Show");
            show.addSlide(ppt.getSlides().get(1));
            properties.setCustomShow(show);
            assertFalse(properties.getCTPresentationProperties().getShowPr().isSetSldRg());
            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                XSLFPresentationProperties read = pptIn.getPresentationProperties();
                assertEquals(Long.valueOf(0), read.getCustomShowId());
                assertEquals(XSLFPresentationProperties.ShowType.KIOSK, read.getShowType());
                read.setCustomShow(null);
                assertNull(read.getCustomShowId());
                assertTrue(read.getCTPresentationProperties().getShowPr().isSetSldAll());
            }
        }
    }

    @Test
    void presentRangeOfSlides() throws IOException {
        try (XMLSlideShow ppt = slides(6)) {
            XSLFPresentationProperties properties = ppt.getPresentationProperties();
            assertNull(properties.getSlideRangeStart());
            assertNull(properties.getSlideRangeEnd());
            assertThrows(IllegalArgumentException.class, () -> properties.setSlideRange(0, 2));
            assertThrows(IllegalArgumentException.class, () -> properties.setSlideRange(3, 2));

            XSLFCustomShow show = ppt.createCustomShow("Show");
            show.addSlide(ppt.getSlides().get(1));
            properties.setCustomShow(show);
            properties.setSlideRange(3, 5);
            assertNull(properties.getCustomShowId());
            assertFalse(properties.getCTPresentationProperties().getShowPr().isSetSldAll());

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                XSLFPresentationProperties read = pptIn.getPresentationProperties();
                assertEquals(Integer.valueOf(3), read.getSlideRangeStart());
                assertEquals(Integer.valueOf(5), read.getSlideRangeEnd());

                // the range stays on slides 3 to 5, whatever their numbers become
                pptIn.removeSlide(5);
                assertRange(read, 3, 5);
                pptIn.removeSlide(0);
                assertRange(read, 2, 4);
                assertEquals(Arrays.asList("Slide 2", "Slide 3", "Slide 4", "Slide 5"), titles(pptIn.getSlides()));
                pptIn.removeSlide(2);
                assertRange(read, 2, 3);
                pptIn.removeSlide(1);
                assertRange(read, 2, 2);
                assertEquals(Arrays.asList("Slide 2", "Slide 5"), titles(pptIn.getSlides()));
                // with no slide left in the range, all slides are presented
                pptIn.removeSlide(1);
                assertNull(read.getSlideRangeStart());
                assertTrue(read.getCTPresentationProperties().getShowPr().isSetSldAll());

                read.setSlideRange(1, 1);
                read.setCustomShow(null);
                assertNull(read.getSlideRangeEnd());
            }
        }
    }

    private static void assertRange(XSLFPresentationProperties properties, int first, int last) {
        assertEquals(Integer.valueOf(first), properties.getSlideRangeStart());
        assertEquals(Integer.valueOf(last), properties.getSlideRangeEnd());
    }

    /**
     * PowerPoint expects the slides of the sections, one section after the other, to be the
     * slides of the presentation in their order
     */
    private static void assertSectionsFollowSlides(XMLSlideShow ppt) {
        List<XSLFSlide> inSections = new ArrayList<>();
        for (XSLFSection section : ppt.getSections()) {
            inSections.addAll(section.getSlides());
        }
        assertEquals(titles(ppt.getSlides()), titles(inSections));
    }

    private static List<String> sectionTitles(XMLSlideShow ppt, int section) {
        return titles(ppt.getSections().get(section).getSlides());
    }

    private static XMLSlideShow twoSections() {
        XMLSlideShow ppt = slides(5);
        List<XSLFSlide> slides = new ArrayList<>(ppt.getSlides());
        XSLFSection first = ppt.createSection("First");
        first.addSlide(slides.get(0));
        first.addSlide(slides.get(1));
        XSLFSection second = ppt.createSection("Second");
        second.addSlide(slides.get(2));
        second.addSlide(slides.get(3));
        second.addSlide(slides.get(4));
        return ppt;
    }

    @Test
    void slideOrderKeepsSections() throws IOException {
        try (XMLSlideShow ppt = twoSections()) {
            assertEquals(Arrays.asList("Slide 1", "Slide 2", "Slide 3", "Slide 4", "Slide 5"), titles(ppt.getSlides()));
            assertSectionsFollowSlides(ppt);

            // within a section
            ppt.setSlideOrder(ppt.getSlides().get(4), 2);
            assertEquals(Arrays.asList("Slide 5", "Slide 3", "Slide 4"), sectionTitles(ppt, 1));
            assertSectionsFollowSlides(ppt);

            // up into another section: the slide takes the place of the one that was there
            ppt.setSlideOrder(ppt.getSlides().get(3), 0);
            assertEquals(Arrays.asList("Slide 3", "Slide 1", "Slide 2"), sectionTitles(ppt, 0));
            assertEquals(Arrays.asList("Slide 5", "Slide 4"), sectionTitles(ppt, 1));
            assertSectionsFollowSlides(ppt);

            // down into another section, to the end
            ppt.setSlideOrder(ppt.getSlides().get(1), 4);
            assertEquals(Arrays.asList("Slide 3", "Slide 2"), sectionTitles(ppt, 0));
            assertEquals(Arrays.asList("Slide 5", "Slide 4", "Slide 1"), sectionTitles(ppt, 1));
            assertSectionsFollowSlides(ppt);

            // down to the first place of the next section
            ppt.setSlideOrder(ppt.getSlides().get(0), 2);
            assertEquals(Collections.singletonList("Slide 2"), sectionTitles(ppt, 0));
            assertEquals(Arrays.asList("Slide 5", "Slide 3", "Slide 4", "Slide 1"), sectionTitles(ppt, 1));
            assertSectionsFollowSlides(ppt);

            // nothing to do
            ppt.setSlideOrder(ppt.getSlides().get(2), 2);
            assertSectionsFollowSlides(ppt);

            // an index that is out of range changes nothing
            XSLFSlide last = ppt.getSlides().get(4);
            assertThrows(IllegalArgumentException.class, () -> ppt.setSlideOrder(last, 5));
            assertThrows(IllegalArgumentException.class, () -> ppt.setSlideOrder(last, -1));
            assertEquals(Arrays.asList("Slide 2", "Slide 5", "Slide 3", "Slide 4", "Slide 1"), titles(ppt.getSlides()));

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(Arrays.asList("Slide 2", "Slide 5", "Slide 3", "Slide 4", "Slide 1"), titles(pptIn.getSlides()));
                assertSectionsFollowSlides(pptIn);
            }
        }
    }

    @Test
    void slideOrderWithoutSections() throws IOException {
        try (XMLSlideShow ppt = slides(3)) {
            ppt.setSlideOrder(ppt.getSlides().get(2), 0);
            assertEquals(Arrays.asList("Slide 3", "Slide 1", "Slide 2"), titles(ppt.getSlides()));
            assertEquals(Collections.emptyList(), ppt.getSections());
            // a section that does not have the slide whose place is taken is left alone
            XSLFSection section = ppt.createSection("Only");
            section.addSlide(ppt.getSlides().get(0));
            ppt.setSlideOrder(ppt.getSlides().get(0), 2);
            assertEquals(Arrays.asList("Slide 1", "Slide 2", "Slide 3"), titles(ppt.getSlides()));
            assertEquals(Collections.singletonList("Slide 3"), titles(section.getSlides()));
        }
    }

    @Test
    void addingToSectionMovesSlide() throws IOException {
        try (XMLSlideShow ppt = twoSections()) {
            List<XSLFSection> sections = ppt.getSections();
            // down, to the end of the next section
            sections.get(1).addSlide(ppt.getSlides().get(0));
            assertEquals(Arrays.asList("Slide 2", "Slide 3", "Slide 4", "Slide 5", "Slide 1"), titles(ppt.getSlides()));
            assertSectionsFollowSlides(ppt);

            // up, to the end of the section before
            sections.get(0).addSlide(ppt.getSlides().get(3));
            assertEquals(Arrays.asList("Slide 2", "Slide 5", "Slide 3", "Slide 4", "Slide 1"), titles(ppt.getSlides()));
            assertSectionsFollowSlides(ppt);

            // the last slide of a section, added to that section, stays
            sections.get(0).addSlide(ppt.getSlides().get(1));
            // and its first slide becomes its last
            sections.get(1).addSlide(ppt.getSlides().get(2));
            assertEquals(Arrays.asList("Slide 2", "Slide 5", "Slide 4", "Slide 1", "Slide 3"), titles(ppt.getSlides()));
            assertSectionsFollowSlides(ppt);

            // a section without slides, between two that have slides
            sections.get(0).addSlide(ppt.getSlides().get(2));
            sections.get(0).addSlide(ppt.getSlides().get(3));
            sections.get(0).addSlide(ppt.getSlides().get(4));
            assertEquals(Collections.emptyList(), sections.get(1).getSlides());
            XSLFSection third = ppt.createSection("Third");
            third.addSlide(ppt.getSlides().get(4));
            third.addSlide(ppt.getSlides().get(0));
            assertEquals(Arrays.asList("Slide 5", "Slide 4", "Slide 1", "Slide 3", "Slide 2"), titles(ppt.getSlides()));
            sections.get(1).addSlide(ppt.getSlides().get(0));
            assertEquals(Arrays.asList("Slide 4", "Slide 1", "Slide 5", "Slide 3", "Slide 2"), titles(ppt.getSlides()));
            assertEquals(Arrays.asList("Slide 4", "Slide 1"), sectionTitles(ppt, 0));
            assertEquals(Collections.singletonList("Slide 5"), sectionTitles(ppt, 1));
            assertSectionsFollowSlides(ppt);

            // the first section, when it has no slides, gets its slide at the start
            sections.get(1).addSlide(ppt.getSlides().get(0));
            sections.get(1).addSlide(ppt.getSlides().get(0));
            assertEquals(Collections.emptyList(), sections.get(0).getSlides());
            sections.get(0).addSlide(ppt.getSlides().get(4));
            assertEquals(Arrays.asList("Slide 2", "Slide 5", "Slide 4", "Slide 1", "Slide 3"), titles(ppt.getSlides()));
            assertSectionsFollowSlides(ppt);

            // a new slide is the last of the last section
            XSLFTextBox box = ppt.createSlide().createTextBox();
            box.setText("Slide 6");
            assertEquals("Slide 6", title(ppt.getSlides().get(5)));
            assertSectionsFollowSlides(ppt);

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(Arrays.asList("Slide 2", "Slide 5", "Slide 4", "Slide 1", "Slide 3", "Slide 6"),
                        titles(pptIn.getSlides()));
                assertSectionsFollowSlides(pptIn);
                // removing sections and slides keeps it so
                pptIn.removeSection(pptIn.getSections().get(1));
                assertSectionsFollowSlides(pptIn);
                pptIn.removeSlide(1);
                assertSectionsFollowSlides(pptIn);
                pptIn.removeSection(pptIn.getSections().get(0));
                assertSectionsFollowSlides(pptIn);
                assertEquals(5, pptIn.getSections().get(0).getSlides().size());
            }
        }
    }

    /**
     * Adds a slide zoom as PowerPoint writes it: a graphic frame for applications that know
     * zooms and, for the others, a picture that links to the slide
     *
     * @return the name of the zoom
     */
    public static String addSlideZoom(XMLSlideShow ppt, XSLFSlide slide, XSLFSlide target, Rectangle anchor) {
        XSLFPictureData image = ppt.addPicture(
                POIDataSamples.getSpreadSheetInstance().readFile("logoKarmokar4.png"), PictureData.PictureType.PNG);
        XSLFPictureShape picture = slide.createPicture(image);
        picture.setAnchor(anchor);
        picture.createHyperlink().linkToSlide(target);
        String embed = picture.getBlip().getEmbed();
        String name = "Slide Zoom to " + ppt.getSlideId(target);
        ((org.openxmlformats.schemas.presentationml.x2006.main.CTPicture) picture.getXmlObject())
                .getNvPicPr().getCNvPr().setName(name);
        long cx = anchor.width * 12700L;
        long cy = anchor.height * 12700L;
        String frame = "<p:graphicFrame" + NAMESPACES + " xmlns:pslz=\"" + SLIDE_ZOOM_NS + "\">"
                + "<p:nvGraphicFramePr><p:cNvPr id=\"" + picture.getShapeId() + "\" name=\"" + name + "\"/>"
                + "<p:cNvGraphicFramePr><a:graphicFrameLocks noChangeAspect=\"1\"/></p:cNvGraphicFramePr><p:nvPr/></p:nvGraphicFramePr>"
                + "<p:xfrm><a:off x=\"" + anchor.x * 12700L + "\" y=\"" + anchor.y * 12700L + "\"/>"
                + "<a:ext cx=\"" + cx + "\" cy=\"" + cy + "\"/></p:xfrm>"
                + "<a:graphic><a:graphicData uri=\"" + SLIDE_ZOOM_NS + "\"><pslz:sldZm>"
                + "<pslz:sldZmObj sldId=\"" + ppt.getSlideId(target) + "\" cId=\"0\">"
                + "<pslz:zmPr id=\"{" + java.util.UUID.randomUUID().toString().toUpperCase(java.util.Locale.ROOT) + "}\" transitionDur=\"1000\">"
                + "<p166:blipFill><a:blip r:embed=\"" + embed + "\"/><a:stretch><a:fillRect/></a:stretch></p166:blipFill>"
                + "<p166:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"" + cx + "\" cy=\"" + cy + "\"/></a:xfrm>"
                + "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom>"
                + "<a:ln w=\"3175\"><a:solidFill><a:prstClr val=\"ltGray\"/></a:solidFill></a:ln></p166:spPr>"
                + "</pslz:zmPr></pslz:sldZmObj></pslz:sldZm></a:graphicData></a:graphic></p:graphicFrame>";
        try (XmlCursor at = picture.getXmlObject().newCursor(); XmlCursor moved = picture.getXmlObject().newCursor();
                XmlCursor from = XmlObject.Factory.parse(frame).newCursor()) {
            at.beginElement(new QName(MC_NS, "AlternateContent", "mc"));
            at.insertNamespace("mc", MC_NS);
            at.beginElement(new QName(MC_NS, "Choice", "mc"));
            at.insertNamespace("pslz", SLIDE_ZOOM_NS);
            at.insertAttributeWithValue("Requires", "pslz");
            from.toFirstChild();
            from.copyXml(at);
            at.toNextToken();
            at.beginElement(new QName(MC_NS, "Fallback", "mc"));
            moved.moveXml(at);
        } catch (XmlException e) {
            throw new IllegalStateException(e);
        }
        return name;
    }

    private static void addZoomFrame(XSLFSlide slide, String namespace, String content) {
        String frame = "<p:graphicFrame" + NAMESPACES + " xmlns:z=\"" + namespace + "\">"
                + "<p:nvGraphicFramePr><p:cNvPr id=\"99\" name=\"Zoom\"/><p:cNvGraphicFramePr/><p:nvPr/></p:nvGraphicFramePr>"
                + "<p:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"3048000\" cy=\"1714500\"/></p:xfrm>"
                + "<a:graphic><a:graphicData uri=\"" + namespace + "\">" + content + "</a:graphicData></a:graphic></p:graphicFrame>";
        try (XmlCursor at = slide.getXmlObject().getCSld().getSpTree().newCursor();
                XmlCursor from = XmlObject.Factory.parse(frame).newCursor()) {
            at.toEndToken();
            from.toFirstChild();
            from.copyXml(at);
        } catch (XmlException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int count(XSLFSlide slide, String text) {
        String xml = slide.getXmlObject().xmlText();
        int count = 0;
        for (int at = xml.indexOf(text); at != -1; at = xml.indexOf(text, at + 1)) {
            count++;
        }
        return count;
    }

    @Test
    void removeSlideThatIsZoomedTo() throws IOException {
        try (XMLSlideShow ppt = slides(4)) {
            List<XSLFSlide> slides = ppt.getSlides();
            String toSecond = addSlideZoom(ppt, slides.get(0), slides.get(1), new Rectangle(40, 150, 200, 112));
            String toThird = addSlideZoom(ppt, slides.get(0), slides.get(2), new Rectangle(300, 150, 200, 112));
            addSlideZoom(ppt, slides.get(3), slides.get(2), new Rectangle(40, 150, 200, 112));

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                XSLFSlide first = pptIn.getSlides().get(0);
                assertEquals(2, count(first, "<mc:AlternateContent"));
                assertEquals(2, count(first, ":sldZmObj "));
                assertTrue(first.getXmlObject().xmlText().contains(toThird));
                XSLFSlide third = pptIn.getSlides().get(2);

                pptIn.removeSlide(2);
                // the zoom to the slide went, with the picture that is shown in its place
                assertEquals(1, count(first, "<mc:AlternateContent"));
                assertEquals(1, count(first, ":sldZmObj "));
                assertFalse(first.getXmlObject().xmlText().contains(toThird));
                assertTrue(first.getXmlObject().xmlText().contains(toSecond));
                assertEquals(0, count(pptIn.getSlides().get(2), "<mc:AlternateContent"));
                assertEquals(0, count(pptIn.getSlides().get(2), "sldZm"));
                // the text box is still there
                assertEquals("Slide 1", title(first));
                assertEquals("Slide 4", title(pptIn.getSlides().get(2)));
                assertFalse(pptIn.getPackage().containPart(third.getPackagePart().getPartName()));

                try (XMLSlideShow pptLess = XSLFTestDataSamples.writeOutAndReadBack(pptIn)) {
                    assertEquals(Arrays.asList("Slide 1", "Slide 2", "Slide 4"), titles(pptLess.getSlides()));
                    assertEquals(1, count(pptLess.getSlides().get(0), ":sldZmObj "));
                    // the slide is only related to the slide it still has a zoom to
                    int related = 0;
                    for (org.apache.poi.ooxml.POIXMLDocumentPart part : pptLess.getSlides().get(0).getRelations()) {
                        if (part instanceof XSLFSlide) {
                            assertSame(pptLess.getSlides().get(1), part);
                            related++;
                        }
                    }
                    assertEquals(1, related);
                }
            }
        }
    }

    @Test
    void removeSectionThatIsZoomedTo() throws IOException {
        try (XMLSlideShow ppt = twoSections()) {
            XSLFSection extra = ppt.createSection("Extra");
            String first = ppt.getSections().get(0).getId();
            String second = ppt.getSections().get(1).getId();
            XSLFSlide slide = ppt.getSlides().get(0);
            // not in an mc:AlternateContent
            addZoomFrame(slide, SECTION_ZOOM_NS, "<z:sectionZm><z:sectionZmObj sectionId=\"" + second + "\"/></z:sectionZm>");
            addZoomFrame(slide, SECTION_ZOOM_NS, "<z:sectionZm><z:sectionZmObj sectionId=\"" + first + "\"/></z:sectionZm>");
            addZoomFrame(slide, SUMMARY_ZOOM_NS, "<z:summaryZm><z:summaryZmObj sectionId=\"" + first + "\"/>"
                    + "<z:summaryZmObj sectionId=\"" + second.toLowerCase(java.util.Locale.ROOT) + "\"/>"
                    + "<z:summaryZmObj sectionId=\"" + extra.getId() + "\"/><z:gridLayout/></z:summaryZm>");

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                XSLFSlide slideIn = pptIn.getSlides().get(0);
                assertEquals(2, count(slideIn, ":sectionZmObj "));
                assertEquals(3, count(slideIn, ":summaryZmObj "));
                assertEquals(3, count(slideIn, "<p:graphicFrame"));

                // the section zoom goes, and the entry of the summary zoom
                pptIn.removeSection(pptIn.getSections().get(1));
                assertEquals(1, count(slideIn, ":sectionZmObj "));
                assertEquals(2, count(slideIn, ":summaryZmObj "));
                assertEquals(2, count(slideIn, "<p:graphicFrame"));
                assertFalse(slideIn.getXmlObject().xmlText().toUpperCase(java.util.Locale.ROOT).contains(second));
                assertEquals("Slide 1", title(slideIn));

                pptIn.removeSection(pptIn.getSections().get(0));
                assertEquals(1, count(slideIn, ":summaryZmObj "));
                assertEquals(1, count(slideIn, "<p:graphicFrame"));
                // the summary zoom goes with its last entry
                pptIn.removeSection(pptIn.getSections().get(0));
                assertEquals(0, count(slideIn, "<p:graphicFrame"));
                assertEquals(Collections.emptyList(), pptIn.getSections());

                try (XMLSlideShow pptNone = XSLFTestDataSamples.writeOutAndReadBack(pptIn)) {
                    assertEquals(5, pptNone.getSlides().size());
                    assertEquals(1, pptNone.getSlides().get(0).getShapes().size());
                }
            }
        }
    }
}
