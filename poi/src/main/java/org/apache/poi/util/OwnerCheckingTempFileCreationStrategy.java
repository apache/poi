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

package org.apache.poi.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.UserPrincipal;

/**
 * Subclass of {@link DefaultTempFileCreationStrategy} that uses the default temporary directory
 * only if it belongs to the user that creates the temporary files in it.
 * Other than that, all behavior is the same as the superclass.
 * <p>
 *     The default directory has the fixed name {@value DefaultTempFileCreationStrategy#POIFILES}
 *     below the system temporary directory, so another user of the same machine can create it first.
 *     The superclass creates it with owner-only permissions, but it takes an existing directory as it is,
 *     and whoever owns that directory can replace the temporary files in it - POI reads some of them
 *     back by path, for instance the SXSSF sheet data and the temporary file that a saved package
 *     is copied from. If your deployment shares the system temporary directory with other local users
 *     and you would rather have POI fail than use such a directory, install this strategy:
 * </p>
 * <pre>{@code
 * TempFile.setTempFileCreationStrategy(new OwnerCheckingTempFileCreationStrategy());
 * }</pre>
 * <p>
 *     The check needs file owners, so it does nothing on file systems without POSIX attributes.
 *     A directory passed to {@link DefaultTempFileCreationStrategy#DefaultTempFileCreationStrategy(java.io.File)}
 *     was chosen by the caller and is not checked.
 * </p>
 *
 * @since 6.0.1
 */
public class OwnerCheckingTempFileCreationStrategy extends DefaultTempFileCreationStrategy {

    @Override
    protected Path getPOIFilesDirectoryPath() throws IOException {
        return checkDirectoryOwner(super.getPOIFilesDirectoryPath());
    }

    /**
     * Checks that an existing directory belongs to the user that creates the temporary files in it.
     * A directory that is not there yet is created owner-only by the superclass.
     *
     * @param dirPath the directory to use for the temporary files
     * @return the directory with symbolic links resolved, so that it can't be redirected after the check
     * @throws IOException if the directory belongs to another user
     */
    static Path checkDirectoryOwner(final Path dirPath) throws IOException {
        if (!Files.isDirectory(dirPath)) {
            // let the superclass create it, or report that it is not a directory
            return dirPath;
        }
        final Path realPath = dirPath.toRealPath();
        if (Files.getFileAttributeView(realPath, PosixFileAttributeView.class) == null) {
            return realPath;
        }
        final UserPrincipal owner = Files.getOwner(realPath);
        // the owner of a new file is the user that creates the temporary files, so no user.name lookup is needed
        final Path probe = Files.createTempFile(realPath, "poi-owner", ".tmp");
        final UserPrincipal user;
        try {
            user = Files.getOwner(probe);
        } finally {
            Files.deleteIfExists(probe);
        }
        if (!owner.equals(user)) {
            throw new IOException("Could not use the temporary directory '" + realPath + "' as it is owned by '"
                    + owner.getName() + "' and not by '" + user.getName()
                    + "' - remove it, or use a TempFileCreationStrategy with a directory of its own");
        }
        return realPath;
    }

}
