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

package org.apache.poi.xwpf.usermodel;

import org.apache.poi.common.usermodel.PictureType;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.ooxml.POIXMLRelation;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.Internal;
import org.apache.poi.util.RandomSingleton;
import org.apache.poi.util.Removal;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTComment;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTComments;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CommentsDocument;

import javax.xml.namespace.QName;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;

/**
 * specifies all of the comments defined in the current document
 */
public class XWPFComments extends POIXMLDocumentPart {

    XWPFDocument document;
    private final List<XWPFComment> comments = new ArrayList<>();
    private final List<XWPFPictureData> pictures = new ArrayList<>();
    private CTComments ctComments;
    /**
     * The comments by the upper case paragraph id of their last paragraph, or {@code null} if
     * they have to be collected again
     */
    private Map<String, XWPFComment> commentsByParaId;

    /**
     * Construct XWPFComments from a package part
     *
     * @param part the package part holding the data of the footnotes,
     */
    public XWPFComments(POIXMLDocumentPart parent, PackagePart part) {
        super(parent, part);

        if (!(getParent() instanceof XWPFDocument)) {
            throw new IllegalStateException("Parent is not a XWPFDocuemnt: " + getParent());
        }
        this.document = (XWPFDocument) getParent();

        if (this.document == null) {
            throw new NullPointerException();
        }
    }

    /**
     * Construct XWPFComments from scratch for a new document.
     */
    public XWPFComments() {
        ctComments = CTComments.Factory.newInstance();
    }

    /**
     * read comments form an existing package
     */
    @Override
    public void onDocumentRead() throws IOException {
        try (InputStream is = getPackagePart().getInputStream()) {
            CommentsDocument doc = CommentsDocument.Factory.parse(is, DEFAULT_XML_OPTIONS);
            ctComments = doc.getComments();
            XWPFDocument.checkNodeDepth(ctComments);
            for (CTComment ctComment : ctComments.getCommentArray()) {
                comments.add(new XWPFComment(ctComment, this));
            }
            paraIdsChanged();
        } catch (XmlException e) {
            throw new POIXMLException("Unable to read comments", e);
        }

        for (POIXMLDocumentPart poixmlDocumentPart : getRelations()) {
            if (poixmlDocumentPart instanceof XWPFPictureData xwpfPicData) {
                pictures.add(xwpfPicData);
                document.registerPackagePictureData(xwpfPicData);
            }
        }
    }

    /**
     * Adds a picture to the comments.
     *
     * @param is     The stream to read image from
     * @param format The format of the picture, see {@link Document}
     * @return the index to this picture (0 based), the added picture can be
     * obtained from {@link #getAllPictures()} .
     * @throws InvalidFormatException If the format of the picture is not known.
     * @throws IOException            If reading the picture-data from the stream fails.
     * @see #addPictureData(InputStream, PictureType)
     */
    public String addPictureData(InputStream is, int format) throws InvalidFormatException, IOException {
        byte[] data = IOUtils.toByteArrayWithMaxLength(is, XWPFPictureData.getMaxImageSize());
        return addPictureData(data, format);
    }

    /**
     * Adds a picture to the comments.
     *
     * @param is     The stream to read image from
     * @param pictureType The {@link PictureType} of the picture
     * @return the index to this picture (0 based), the added picture can be
     * obtained from {@link #getAllPictures()} .
     * @throws InvalidFormatException If the pictureType of the picture is not known.
     * @throws IOException            If reading the picture-data from the stream fails.
     * @since 5.2.3
     */
    public String addPictureData(InputStream is, PictureType pictureType) throws InvalidFormatException, IOException {
        byte[] data = IOUtils.toByteArrayWithMaxLength(is, XWPFPictureData.getMaxImageSize());
        return addPictureData(data, pictureType);
    }

    /**
     * Adds a picture to the comments.
     *
     * @param pictureData The picture data
     * @param format      The format of the picture, see {@link Document}
     * @return the index to this picture (0 based), the added picture can be
     * obtained from {@link #getAllPictures()} .
     * @throws InvalidFormatException If the format of the picture is not known.
     * @deprecated use {@link #addPictureData(byte[], PictureType)} instead.
     */
    @Deprecated
    @Removal(version = "7.0.0")
    public String addPictureData(byte[] pictureData, int format) throws InvalidFormatException {
        return addPictureData(pictureData, PictureType.findByOoxmlId(format));
    }

    /**
     * Adds a picture to the comments.
     *
     * @param pictureData The picture data
     * @param pictureType The {@link PictureType} of the picture.
     * @return the index to this picture (0 based), the added picture can be
     * obtained from {@link #getAllPictures()} .
     * @throws InvalidFormatException If the pictureType of the picture is not known.
     * @since 5.2.3
     */
    public String addPictureData(byte[] pictureData, PictureType pictureType) throws InvalidFormatException {
        if (pictureType == null) {
            throw new InvalidFormatException("pictureType is not supported");
        }
        XWPFPictureData xwpfPicData = document.findPackagePictureData(pictureData);
        POIXMLRelation relDesc = XWPFPictureData.getRelationForType(pictureType.ooxmlId);

        if (xwpfPicData == null) {
            /* Part doesn't exist, create a new one */
            int idx = getXWPFDocument().getNextPicNameNumber(pictureType);
            xwpfPicData = (XWPFPictureData) createRelationship(relDesc, XWPFFactory.getInstance(), idx);
            /* write bytes to new part */
            PackagePart picDataPart = xwpfPicData.getPackagePart();
            try (OutputStream out = picDataPart.getOutputStream()) {
                out.write(pictureData);
            } catch (IOException e) {
                throw new POIXMLException(e);
            }

            document.registerPackagePictureData(xwpfPicData);
            pictures.add(xwpfPicData);
            return getRelationId(xwpfPicData);
        } else if (!getRelations().contains(xwpfPicData)) {
            /*
             * Part already existed, but was not related so far. Create
             * relationship to the already existing part and update
             * POIXMLDocumentPart data.
             */
            // TODO add support for TargetMode.EXTERNAL relations.
            RelationPart rp = addRelation(null, XWPFRelation.IMAGES, xwpfPicData);
            pictures.add(xwpfPicData);
            return rp.getRelationship().getId();
        } else {
            /* Part already existed, get relation id and return it */
            return getRelationId(xwpfPicData);
        }
    }

    /**
     * save and commit comments
     */
    @Override
    protected void commit() throws IOException {
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(
                CTComments.type.getName().getNamespaceURI(), "comments"));
        PackagePart part = getPackagePart();
        try (OutputStream out = part.getOutputStream()) {
            ctComments.save(out, xmlOptions);
        }
    }

    public List<XWPFPictureData> getAllPictures() {
        return Collections.unmodifiableList(pictures);
    }

    /**
     * Gets the underlying CTComments object for the comments.
     *
     * @return CTComments object
     */
    public CTComments getCtComments() {
        return ctComments;
    }

    /**
     * set a new comments
     */
    @Internal
    public void setCtComments(CTComments ctComments) {
        this.ctComments = ctComments;
    }

    /**
     * Get the list of {@link XWPFComment} in the Comments part.
     */
    public List<XWPFComment> getComments() {
        return Collections.unmodifiableList(comments);
    }

    /**
     * Get the specified comment by position
     *
     * @param pos Array position of the comment
     */
    public XWPFComment getComment(int pos) {
        if (pos >= 0 && pos < ctComments.sizeOfCommentArray()) {
            return getComments().get(pos);
        }
        return null;
    }

    /**
     * Get the specified comment by comment id
     *
     * @param id comment id
     * @return the specified comment
     */
    public XWPFComment getCommentByID(String id) {
        for (XWPFComment comment : comments) {
            if (comment.getId().equals(id)) {
                return comment;
            }
        }
        return null;
    }

    /**
     * Gets the comment whose last paragraph has the given paragraph id ({@code w14:paraId}).
     * This is how the other comment parts of a document refer to a comment. The first such
     * comment is returned if there are several.
     *
     * @param paraId the paragraph id, in hexadecimal; the case of the letters does not matter
     * @return the comment, or {@code null} if there is none
     * @see XWPFComment#getParaId()
     * @since 6.1.0
     */
    public XWPFComment getCommentByParaId(String paraId) {
        if (paraId == null) {
            return null;
        }
        String key = paraId.toUpperCase(Locale.ROOT);
        boolean collected = commentsByParaId == null;
        if (collected) {
            collectParaIds();
        }
        XWPFComment comment = commentsByParaId.get(key);
        if (comment != null && !collected && !key.equalsIgnoreCase(comment.getParaId())) {
            // the paragraphs of the comment were changed since the ids were collected
            collectParaIds();
            comment = commentsByParaId.get(key);
        }
        return comment;
    }

    private void collectParaIds() {
        Map<String, XWPFComment> map = new HashMap<>();
        for (XWPFComment comment : comments) {
            String id = comment.getParaId();
            if (id != null) {
                map.putIfAbsent(id.toUpperCase(Locale.ROOT), comment);
            }
        }
        commentsByParaId = map;
    }

    /**
     * To be called when a comment or a paragraph of a comment is added or removed, as the
     * paragraph ids of the comments are collected again after that
     */
    void paraIdsChanged() {
        commentsByParaId = null;
    }

    /**
     * Get the specified comment by ctComment
     */
    public XWPFComment getComment(CTComment ctComment) {
        for (XWPFComment comment : comments) {
            if (comment.getCtComment() == ctComment) {
                return comment;
            }
        }
        return null;
    }

    /**
     * Create a new comment and add it to the document.
     *
     * @param cid comment Id
     */
    public XWPFComment createComment(BigInteger cid) {
        CTComment ctComment = ctComments.addNewComment();
        ctComment.setId(cid);
        XWPFComment comment = new XWPFComment(ctComment, this);
        comments.add(comment);
        paraIdsChanged();
        return comment;
    }

    /**
     * Remove the specified comment if present.
     *
     * @param pos Array position of the comment to be removed
     * @return True if the comment was removed.
     * @see #removeComment(int, boolean)
     */
    public boolean removeComment(int pos) {
        return removeComment(pos, false);
    }

    /**
     * Removes the specified comment if present.
     * <p>
     * With {@code removeUnusedParts}, the pictures and hyperlink targets that only the removed
     * comment referred to are removed as well, in the same way as with
     * {@link XWPFDocument#removeBodyElement(int, boolean)}. The references to the comment in the
     * document are left alone.
     * <p>
     * What the other comment parts of the document have for the comment is removed with it:
     * its resolved state, its durable id and its UTC date. The replies to the comment are not
     * removed, they become comments that reply to nothing.
     *
     * @param pos Array position of the comment to be removed
     * @param removeUnusedParts whether to remove the relations and parts only the comment used
     * @return True if the comment was removed.
     * @since 6.1.0
     */
    public boolean removeComment(int pos, boolean removeUnusedParts) {
        if (pos >= 0 && pos < ctComments.sizeOfCommentArray()) {
            XWPFComment comment = comments.get(pos);
            String paraId = comment.getParaId();
            XWPFRemovedContent removed = XWPFRemovedContent.of(comment, removeUnusedParts);
            if (removed != null) {
                removed.collect(ctComments.getCommentArray(pos));
            }
            comments.remove(pos);
            paraIdsChanged();
            ctComments.removeComment(pos);
            removeEntries(paraId);
            if (removed != null) {
                removed.release();
            }
            return true;
        }
        return false;
    }

    /**
     * Removes what the other comment parts of the document have for a removed comment, unless
     * a comment that is left has the same paragraph id
     */
    private void removeEntries(String paraId) {
        XWPFDocument doc = getXWPFDocument();
        if (paraId == null || doc == null || getCommentByParaId(paraId) != null) {
            return;
        }
        if (doc.getDocCommentsExtended() != null) {
            doc.getDocCommentsExtended().removeCommentEx(paraId);
        }
        if (doc.getDocCommentsIds() != null) {
            for (String durableId : doc.getDocCommentsIds().removeCommentId(paraId)) {
                if (doc.getDocCommentsExtensible() != null) {
                    doc.getDocCommentsExtensible().removeCommentExtensible(durableId);
                }
            }
        }
    }

    /**
     * @return a paragraph id that no comment has, 8 hexadecimal digits
     */
    String newParaId() {
        String id;
        do {
            id = newId();
        } while (getCommentByParaId(id) != null);
        return id;
    }

    /**
     * @return a random id as the comment parts take it: 8 hexadecimal digits, more than 0
     *         and less than 0x7FFFFFFF
     */
    static String newId() {
        return String.format(Locale.ROOT, "%08X", 1 + RandomSingleton.getInstance().nextInt(0x7FFFFFFE));
    }

    /**
     * Removes the relations removed content used and nothing left in the comments does,
     * with their parts, and keeps the list of pictures in step
     *
     * @see XWPFRemovedContent#release()
     */
    void removeUnusedRelations(XWPFRemovedContent removed) {
        for (POIXMLDocumentPart part : removed.removeUnusedRelations(ctComments, this::removeRelationAndUnusedPart)) {
            pictures.removeIf(p -> p == part);
        }
    }

    public XWPFDocument getXWPFDocument() {
        if (null != document) {
            return document;
        }
        return (XWPFDocument) getParent();
    }

    public void setXWPFDocument(XWPFDocument document) {
        this.document = document;
    }

}
