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
