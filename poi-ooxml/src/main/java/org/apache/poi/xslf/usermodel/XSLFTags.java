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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.xml.namespace.QName;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;
import org.openxmlformats.schemas.presentationml.x2006.main.CTStringTag;
import org.openxmlformats.schemas.presentationml.x2006.main.CTTagList;
import org.openxmlformats.schemas.presentationml.x2006.main.TagLstDocument;

/**
 * A tags part of a presentation ({@code ppt/tags/tag1.xml}): names with a text value that
 * add-ins and other programs attach to the presentation, a slide or a shape to keep their own
 * data.
 * <p>
 * A part that cannot be parsed is logged and left as it is: saving the presentation writes it
 * back unchanged.
 *
 * @see XMLSlideShow#getTagsParts()
 * @see XSLFSheet#getTagsParts()
 * @since 6.1.0
 */
public class XSLFTags extends POIXMLDocumentPart {
    private static final Logger LOG = PoiLogManager.getLogger(XSLFTags.class);

    private CTTagList bean;

    /**
     * Construct an empty part for a new presentation.
     */
    XSLFTags() {
        bean = CTTagList.Factory.newInstance();
    }

    /**
     * Construct the part from a package part
     *
     * @param part the package part holding the data
     */
    XSLFTags(PackagePart part) throws IOException {
        super(part);
        try (InputStream is = part.getInputStream()) {
            bean = TagLstDocument.Factory.parse(is, DEFAULT_XML_OPTIONS).getTagLst();
        } catch (XmlException e) {
            LOG.atWarn().withThrowable(e).log("Unable to read {}, it is ignored", part.getPartName());
        }
    }

    @Override
    protected void commit() throws IOException {
        if (bean == null) {
            // not parsed, so the part is left as it was read
            return;
        }
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(
                CTTagList.type.getName().getNamespaceURI(), "tagLst"));
        try (OutputStream out = getPackagePart().getOutputStream()) {
            bean.save(out, xmlOptions);
        }
    }

    /**
     * @return the underlying XML bean, or {@code null} if the part could not be parsed
     */
    public CTTagList getCTTagList() {
        return bean;
    }

    /**
     * Gets the tags of the part.
     *
     * @return the values of the tags by name, in the order of the part, not modifiable. If a
     *         name is there more than once, its first value is returned.
     */
    public Map<String, String> getTags() {
        Map<String, String> tags = new LinkedHashMap<>();
        if (bean != null) {
            for (CTStringTag tag : bean.getTagArray()) {
                tags.putIfAbsent(tag.getName(), tag.getVal());
            }
        }
        return Collections.unmodifiableMap(tags);
    }

    /**
     * Sets the value of a tag, adding the tag if the part does not have it.
     *
     * @param name the name of the tag. PowerPoint writes the names in upper case.
     * @param value the value of the tag
     * @since 6.1.0
     */
    public void setTag(String name, String value) {
        if (name == null || value == null) {
            throw new IllegalArgumentException("name and value must not be null");
        }
        if (bean == null) {
            throw new IllegalStateException("the tags part could not be parsed");
        }
        for (CTStringTag tag : bean.getTagArray()) {
            if (name.equals(tag.getName())) {
                tag.setVal(value);
                return;
            }
        }
        CTStringTag tag = bean.addNewTag();
        tag.setName(name);
        tag.setVal(value);
    }

    /**
     * Removes a tag.
     *
     * @param name the name of the tag, as it is written in the part
     * @return whether the part had the tag
     * @since 6.1.0
     */
    public boolean removeTag(String name) {
        boolean removed = false;
        if (bean != null) {
            for (int i = bean.sizeOfTagArray() - 1; i >= 0; i--) {
                if (bean.getTagArray(i).getName().equals(name)) {
                    bean.removeTag(i);
                    removed = true;
                }
            }
        }
        return removed;
    }

    /**
     * @param name the name of a tag, as it is written in the part
     * @return the value of the tag, or {@code null} if the part does not have it
     */
    public String getTag(String name) {
        return getTags().get(name);
    }
}
