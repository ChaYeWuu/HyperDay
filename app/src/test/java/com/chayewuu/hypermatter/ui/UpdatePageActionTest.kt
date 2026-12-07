package com.chayewuu.hypermatter.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdatePageActionTest {
    @Test fun silentRefreshKeepsCheckActionBeforeAndAfterNoUpdateResult() {
        assertEquals(UpdatePageAction.CHECK, action(checking = false))
        assertEquals(UpdatePageAction.CHECK, action(checking = true, silent = true))
        assertEquals(UpdatePageAction.CHECK, action(checking = false, silent = true))
    }

    @Test fun manualCheckHasExplicitBusyAction() {
        assertEquals(UpdatePageAction.CHECKING, action(checking = true, silent = false))
    }

    @Test fun silentRefreshPreservesKnownDownloadAndInstallActions() {
        assertEquals(UpdatePageAction.DOWNLOAD, action(checking = true, silent = true, update = true))
        assertEquals(UpdatePageAction.INSTALL, action(checking = true, silent = true, update = true, complete = true))
    }

    @Test fun downloadProgressWinsOverBackgroundCheck() {
        assertEquals(UpdatePageAction.DOWNLOADING, action(checking = true, silent = true, downloading = true, update = true))
    }

    private fun action(
        checking: Boolean = false,
        silent: Boolean = false,
        downloading: Boolean = false,
        update: Boolean = false,
        complete: Boolean = false,
    ) = updatePageAction(checking, silent, downloading, update, complete)
}
