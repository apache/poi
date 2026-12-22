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

import com.microsoft.schemas.office.powerpoint.x2010.main.CTSectionSlideIdList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.microsoft.schemas.office.powerpoint.x2010.main.CTSection;
import com.microsoft.schemas.office.powerpoint.x2010.main.CTSectionSlideIdListEntry;

/**
 * A section of a presentation: a named group of consecutive slides, as PowerPoint 2010 and
 * later show in the slide list.
 *
 * @see XMLSlideShow#getSections()
 * @see XSLFSlide#getSection()
 * @since 6.1.0
 */
public class XSLFSection {
    private final CTSection ctSection;
    private final XMLSlideShow slideShow;

    XSLFSection(CTSection ctSection, XMLSlideShow slideShow) {
        this.ctSection = ctSection;
        this.slideShow = slideShow;
    }

    /**
     * @return the underlying XML bean
     */
    public CTSection getCTSection() {
        return ctSection;
    }

    /**
     * @return the name of the section, or {@code null} if it has none
     */
    public String getName() {
        return ctSection.getName();
    }

    /**
     * @param name the name of the section
     * @since 6.1.0
     */
    public void setName(String name) {
        ctSection.setName(name);
    }

    /**
     * Puts a slide at the end of this section, taking it out of the section it is in.
     * <p>
     * PowerPoint expects the slides of a section to follow one another in the slides of the
     * presentation, the sections being in the same order as their slides. So the slide is
     * also moved in the presentation, see {@link XMLSlideShow#getSlides()}: to after the
     * slide that was the last of this section or, if the section had no slides, to after the
     * last slide of the sections before it.
     *
     * @param slide a slide of the presentation
     * @throws IllegalArgumentException if the slide is not one of the presentation
     * @since 6.1.0
     */
    public void addSlide(XSLFSlide slide) {
        Long slideId = slideShow.getSlideId(slide);
        if (slideId == null) {
            throw new IllegalArgumentException("the slide is not part of the presentation");
        }
        // the slide to put it after: the last of this section, or of the sections before it
        XSLFSlide anchor = null;
        boolean found = false;
        for (XSLFSection section : slideShow.getSections()) {
            section.removeSlideId(slideId);
            if (!found) {
                List<XSLFSlide> slides = section.getSlides();
                if (!slides.isEmpty()) {
                    anchor = slides.get(slides.size() - 1);
                }
                // XMLBeans has one object for an element
                found = section.ctSection == ctSection;
            }
        }
        CTSectionSlideIdList list = ctSection.getSldIdLst() == null ? ctSection.addNewSldIdLst() : ctSection.getSldIdLst();
        list.addNewSldId().setId(slideId);

        List<XSLFSlide> all = slideShow.getSlides();
        int oldIndex = all.indexOf(slide);
        int anchorIndex = anchor == null ? -1 : all.indexOf(anchor);
        slideShow.moveSlide(oldIndex, oldIndex <= anchorIndex ? anchorIndex : anchorIndex + 1);
    }

    /**
     * Adds a slide id before or after another one of this section
     */
    void insertSlideId(long slideId, long otherId, boolean after) {
        CTSectionSlideIdList list = ctSection.getSldIdLst();
        for (int i = 0; i < list.sizeOfSldIdArray(); i++) {
            if (list.getSldIdArray(i).getId() == otherId) {
                list.insertNewSldId(after ? i + 1 : i).setId(slideId);
                return;
            }
        }
    }

    void removeSlideId(long slideId) {
        CTSectionSlideIdList list = ctSection.getSldIdLst();
        for (int i = list == null ? -1 : list.sizeOfSldIdArray() - 1; i >= 0; i--) {
            if (list.getSldIdArray(i).getId() == slideId) {
                list.removeSldId(i);
            }
        }
    }

    /**
     * @return the id of the section, a GUID in braces, or {@code null} if it has none
     */
    public String getId() {
        return ctSection.getId();
    }

    /**
     * Gets the slides of the section. A slide the section lists that the presentation does
     * not have is left out.
     *
     * @return the slides in the order of the section, not modifiable, empty if the section
     *         has none
     */
    public List<XSLFSlide> getSlides() {
        List<XSLFSlide> slides = new ArrayList<>();
        if (ctSection.getSldIdLst() != null) {
            for (CTSectionSlideIdListEntry entry : ctSection.getSldIdLst().getSldIdArray()) {
                XSLFSlide slide = slideShow.getSlideById(entry.getId());
                if (slide != null) {
                    slides.add(slide);
                }
            }
        }
        return Collections.unmodifiableList(slides);
    }

    boolean hasSlideId(long slideId) {
        if (ctSection.getSldIdLst() != null) {
            for (CTSectionSlideIdListEntry entry : ctSection.getSldIdLst().getSldIdArray()) {
                if (entry.getId() == slideId) {
                    return true;
                }
            }
        }
        return false;
    }
}
