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

import org.openxmlformats.schemas.presentationml.x2006.main.CTCustomShow;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideRelationshipList;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideRelationshipListEntry;

/**
 * A custom show of a presentation: a named list of its slides, in an order of its own, that
 * can be presented in place of the whole presentation. A slide can be in a custom show more
 * than once.
 *
 * @see XMLSlideShow#getCustomShows()
 * @see XMLSlideShow#createCustomShow(String)
 * @since 6.1.0
 */
public class XSLFCustomShow {
    private final CTCustomShow ctCustomShow;
    private final XMLSlideShow slideShow;

    XSLFCustomShow(CTCustomShow ctCustomShow, XMLSlideShow slideShow) {
        this.ctCustomShow = ctCustomShow;
        this.slideShow = slideShow;
    }

    /**
     * @return the underlying XML bean
     */
    public CTCustomShow getCTCustomShow() {
        return ctCustomShow;
    }

    /**
     * @return the name of the custom show
     */
    public String getName() {
        return ctCustomShow.getName();
    }

    /**
     * @param name the name of the custom show
     */
    public void setName(String name) {
        ctCustomShow.setName(name);
    }

    /**
     * @return the id of the custom show, which the presentation properties and links to the
     *         custom show refer to it by
     */
    public long getId() {
        return ctCustomShow.getId();
    }

    /**
     * Gets the slides of the custom show. An entry of the custom show for a slide that the
     * presentation does not have is left out.
     *
     * @return the slides in the order they are shown in, not modifiable, empty if there
     *         are none
     */
    public List<XSLFSlide> getSlides() {
        List<XSLFSlide> slides = new ArrayList<>();
        CTSlideRelationshipList list = ctCustomShow.getSldLst();
        if (list != null) {
            for (CTSlideRelationshipListEntry entry : list.getSldArray()) {
                if (slideShow.getRelationById(entry.getId()) instanceof XSLFSlide slide) {
                    slides.add(slide);
                }
            }
        }
        return Collections.unmodifiableList(slides);
    }

    /**
     * Adds a slide to the end of the custom show. A slide that is in the custom show already
     * is shown again.
     *
     * @param slide a slide of the presentation
     * @throws IllegalArgumentException if the slide is not one of the presentation
     */
    public void addSlide(XSLFSlide slide) {
        getOrAddList().addNewSld().setId(relationId(slide));
    }

    /**
     * Sets the slides of the custom show.
     *
     * @param slides slides of the presentation, in the order to show them in
     * @throws IllegalArgumentException if one of the slides is not one of the presentation,
     *         in which case the custom show is not changed
     */
    public void setSlides(List<? extends XSLFSlide> slides) {
        List<String> ids = new ArrayList<>();
        for (XSLFSlide slide : slides) {
            ids.add(relationId(slide));
        }
        CTSlideRelationshipList list = getOrAddList();
        for (int i = list.sizeOfSldArray() - 1; i >= 0; i--) {
            list.removeSld(i);
        }
        for (String id : ids) {
            list.addNewSld().setId(id);
        }
    }

    /**
     * Takes a slide out of the custom show, wherever the custom show has it.
     *
     * @param slide a slide
     * @return whether the custom show had the slide
     */
    public boolean removeSlide(XSLFSlide slide) {
        String relId = slide == null ? null : slideShow.getRelationId(slide);
        return relId != null && removeRelationId(relId);
    }

    boolean removeRelationId(String relId) {
        boolean removed = false;
        CTSlideRelationshipList list = ctCustomShow.getSldLst();
        for (int i = list == null ? -1 : list.sizeOfSldArray() - 1; i >= 0; i--) {
            if (relId.equals(list.getSldArray(i).getId())) {
                list.removeSld(i);
                removed = true;
            }
        }
        return removed;
    }

    private CTSlideRelationshipList getOrAddList() {
        return ctCustomShow.getSldLst() == null ? ctCustomShow.addNewSldLst() : ctCustomShow.getSldLst();
    }

    private String relationId(XSLFSlide slide) {
        String relId = slide == null || !slideShow.getSlides().contains(slide) ? null : slideShow.getRelationId(slide);
        if (relId == null) {
            throw new IllegalArgumentException("the slide is not part of the presentation");
        }
        return relId;
    }
}
