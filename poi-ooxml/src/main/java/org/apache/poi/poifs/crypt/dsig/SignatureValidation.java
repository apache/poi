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


package org.apache.poi.poifs.crypt.dsig;

import java.security.cert.X509Certificate;
import java.util.List;

import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationship;

/**
 * The result of {@link SignaturePart#validateWithDetails()}. Besides whether the signature is valid, it
 * tells whether the signed content is unchanged, and which parts and relationships of the package the
 * signature doesn't cover.
 * <p>
 * A signature which is not {@link #isValid() valid}, but whose {@link #isSignedContentValid() signed
 * content is}, covers only some of the content: a relationship which is expected to be signed was added
 * after signing, or was left out by the signer. Which of these is the case can't be told from the document.
 *
 * @since 6.1.0
 */
public final class SignatureValidation {
    /** The result for a signature which doesn't match the signed content */
    static final SignatureValidation INVALID = new SignatureValidation(false, false, List.of(), List.of(), null, List.of());

    private final boolean valid;
    private final boolean signedContentValid;
    private final List<PackagePart> unsignedParts;
    private final List<PackageRelationship> unsignedRelationships;
    private final X509Certificate signer;
    private final List<X509Certificate> certChain;

    SignatureValidation(boolean valid, boolean signedContentValid, List<PackagePart> unsignedParts,
            List<PackageRelationship> unsignedRelationships, X509Certificate signer, List<X509Certificate> certChain) {
        this.valid = valid;
        this.signedContentValid = signedContentValid;
        this.unsignedParts = List.copyOf(unsignedParts);
        this.unsignedRelationships = List.copyOf(unsignedRelationships);
        this.signer = signer;
        this.certChain = certChain == null ? List.of() : List.copyOf(certChain);
    }

    /**
     * @return true, if the signature is valid, which is the result of {@link SignaturePart#validate()}
     */
    public boolean isValid() {
        return valid;
    }

    /**
     * This says nothing about content which the signature doesn't cover: the document can show other
     * content than the signed one. Use {@link #isValid()} to decide if a document can be relied upon.
     *
     * @return true, if the signature value is correct and everything the signature covers is unchanged
     */
    public boolean isSignedContentValid() {
        return signedContentValid;
    }

    /**
     * The parts which the signature doesn't cover, also when it is {@link #isValid() valid}: signers
     * leave out some parts, e.g. the document properties, so this is rarely empty. The parts of the
     * signatures and the relationships parts are not included, see {@link #getUnsignedRelationships()}
     * for the latter.
     *
     * @return the parts which are not covered, empty if the {@link #isSignedContentValid() signed content}
     *          is not valid
     */
    public List<PackagePart> getUnsignedParts() {
        return unsignedParts;
    }

    /**
     * The relationships of the package and its parts which the signature doesn't cover, also when it is
     * {@link #isValid() valid}, see {@link #getUnsignedParts()}. The relationships of the signatures are
     * not included. {@link PackageRelationship#getSource()} is {@code null} for those of the package.
     *
     * @return the relationships which are not covered, empty if the
     *          {@link #isSignedContentValid() signed content} is not valid
     */
    public List<PackageRelationship> getUnsignedRelationships() {
        return unsignedRelationships;
    }

    /**
     * @return the signer certificate, {@code null} if the {@link #isSignedContentValid() signed content}
     *          is not valid. Whether the certificate is trusted is not checked
     */
    public X509Certificate getSigner() {
        return signer;
    }

    /**
     * @return the certificate chain of the signer, empty if the {@link #isSignedContentValid() signed
     *          content} is not valid
     */
    public List<X509Certificate> getCertChain() {
        return certChain;
    }
}
