package br.vendas.app.updates

import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateStateTest {
    private val available = PlayUpdateInfo(availability = UpdateAvailability.UPDATE_AVAILABLE, flexibleAllowed = true)

    @Test
    fun `a newer version on Play is offered`() {
        assertEquals(UpdateState.Available, updateState(available, dismissed = false))
    }

    @Test
    fun `not now hides the offer`() {
        assertEquals(UpdateState.Hidden, updateState(available, dismissed = true))
    }

    @Test
    fun `nothing is offered when Play has no newer version or did not answer`() {
        assertEquals(UpdateState.Hidden, updateState(PlayUpdateInfo(availability = UpdateAvailability.UPDATE_NOT_AVAILABLE), dismissed = false))
        assertEquals(UpdateState.Hidden, updateState(PlayUpdateInfo(), dismissed = false))
    }

    @Test
    fun `nothing is offered when Play does not allow a background download`() {
        assertEquals(UpdateState.Hidden, updateState(available.copy(flexibleAllowed = false), dismissed = false))
    }

    @Test
    fun `a download shows its progress, even after not now`() {
        val downloading = available.copy(installStatus = InstallStatus.DOWNLOADING, bytesDownloaded = 250, totalBytes = 1000)
        assertEquals(UpdateState.Downloading(25), updateState(downloading, dismissed = true))
        assertEquals(UpdateState.Downloading(null), updateState(available.copy(installStatus = InstallStatus.PENDING), dismissed = false))
    }

    @Test
    fun `a finished download asks to restart, even after not now`() {
        val downloaded = PlayUpdateInfo(availability = UpdateAvailability.UPDATE_NOT_AVAILABLE, installStatus = InstallStatus.DOWNLOADED)
        assertEquals(UpdateState.Downloaded, updateState(downloaded, dismissed = true))
    }

    @Test
    fun `the banner leaves while Play installs`() {
        assertEquals(UpdateState.Hidden, updateState(available.copy(installStatus = InstallStatus.INSTALLING), dismissed = false))
    }

    @Test
    fun `a failed or canceled download offers the update again`() {
        assertEquals(UpdateState.Available, updateState(available.copy(installStatus = InstallStatus.FAILED), dismissed = false))
        assertEquals(UpdateState.Available, updateState(available.copy(installStatus = InstallStatus.CANCELED), dismissed = false))
    }

    @Test
    fun `download percent stays between 0 and 100`() {
        assertNull(downloadPercent(10, 0))
        assertEquals(0, downloadPercent(0, 500))
        assertEquals(100, downloadPercent(600, 500))
    }
}
