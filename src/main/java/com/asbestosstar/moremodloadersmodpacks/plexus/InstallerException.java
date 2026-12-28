/* Adapted from Plexus Mod Loader v3.0.0 (rigelx2b/Plexus-Mod-Loader).
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */
package com.asbestosstar.moremodloadersmodpacks.plexus;

/** An installation that cannot go on; the message tells the user what to do. */
import java.io.IOException;

final class InstallerException extends IOException {

    private static final long serialVersionUID = 1L;

    InstallerException(String message) {
        super(message);
    }

    InstallerException(String message, Throwable cause) {
        super(message, cause);
    }
}
