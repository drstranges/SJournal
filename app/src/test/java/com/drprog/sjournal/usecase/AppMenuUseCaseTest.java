package com.drprog.sjournal.usecase;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.view.View;

import com.drprog.sjournal.BuildConfig;
import com.drprog.sjournal.PrefsActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.dialogs.AboutDialog;
import com.drprog.sjournal.dialogs.HelpDialog;
import com.drprog.sjournal.dialogs.VersionRestrictionDialog;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The app's own menu: settings, backing up and restoring the journal, help and about; and the
 * card that offers the pro version.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class AppMenuUseCaseTest {

    private JournalApp app;

    @Before
    public void setUp() {
        app = new JournalApp();
        app.givenJournal("Adams");
        app.launch();
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void settings_open() {
        app.menu(R.id.menu_settings);

        Intent intent = app.startedActivity();
        assertNotNull(intent);
        assertEquals(PrefsActivity.class.getName(), intent.getComponent().getClassName());
    }

    @Test
    public void backup_asksWhereToSave() {
        app.menu(R.id.menu_database_export);

        Intent intent = app.startedActivity();
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.getAction());
        assertEquals("sjournal_backup.dbk", intent.getStringExtra(Intent.EXTRA_TITLE));
    }

    @Test
    public void restore_warnsFirst_thenAsksForTheFile() {
        app.menu(R.id.menu_database_restore);
        assertEquals(app.string(R.string.dialog_database_restore_title), app.alertTitle());
        assertEquals("nothing picked before OK", null, app.startedActivity());

        app.confirm();

        assertEquals(Intent.ACTION_OPEN_DOCUMENT, app.startedActivity().getAction());
    }

    @Test
    public void help_isShown_andClosedByClose() {
        app.menu(R.id.menu_help);
        HelpDialog help = (HelpDialog) app.fragment("dialog");
        AlertDialog dialog = (AlertDialog) help.getDialog();
        assertTrue(dialog.isShowing());

        app.tap(dialog.getButton(DialogInterface.BUTTON_POSITIVE));

        assertFalse(app.isShown("dialog"));
    }

    @Test
    public void helpVideos_openTheEnglishPlaylist() {
        assertVideosOpen("PLOssVxi87G4E");
    }

    @Test
    @Config(qualifiers = "pl")
    public void helpVideos_inALanguageWithoutItsOwn_openTheEnglishPlaylist() {
        assertVideosOpen("PLOssVxi87G4E");
    }

    @Test
    @Config(qualifiers = "ru")
    public void helpVideos_inRussian_openTheRussianPlaylist() {
        assertVideosOpen("PLCeLcD8jW5-g");
    }

    @Test
    @Config(qualifiers = "uk")
    public void helpVideos_inUkrainian_openTheUkrainianPlaylist() {
        assertVideosOpen("PLTfaXn1Gao0U");
    }

    private void assertVideosOpen(String playlist) {
        app.menu(R.id.menu_help);
        AlertDialog dialog = (AlertDialog) ((HelpDialog) app.fragment("dialog")).getDialog();

        app.tap(dialog.getButton(DialogInterface.BUTTON_NEUTRAL));

        Intent video = app.startedActivity();
        assertEquals(Intent.ACTION_VIEW, video.getAction());
        assertEquals("https://www.youtube.com/playlist?list=" + playlist, video.getDataString());
    }

    @Test
    public void about_linksToTheStoreTheProjectAndTheDeveloper() {
        app.menu(R.id.menu_about);
        assertTrue(app.fragment("dialog") instanceof AboutDialog);
        View about = app.fragment("dialog").getView();
        String title = ((android.widget.TextView) about.findViewById(R.id.textView1)).getText()
                .toString();
        assertTrue(title, title.contains(BuildConfig.VERSION_NAME));

        app.tap(about.findViewById(R.id.button1));
        assertEquals(BuildConfig.URI_MARKET, app.startedActivity().getDataString());
        app.tap(about.findViewById(R.id.button2));
        assertEquals(BuildConfig.GITHUB_URL, app.startedActivity().getDataString());
        app.tap(about.findViewById(R.id.button3));
        assertEmailToDeveloper(app.startedActivity());
    }

    @Test
    public void proVersionCard_linksToTheProVersion() {
        VersionRestrictionDialog.newInstance().show(app.fm(), "dialog");
        app.settle();
        View card = app.fragment("dialog").getView();

        app.tap(card.findViewById(R.id.button1));
        assertEquals(BuildConfig.URI_MARKET_URL_FULL, app.startedActivity().getDataString());
        app.tap(card.findViewById(R.id.button2));
        assertEquals(BuildConfig.GITHUB_URL, app.startedActivity().getDataString());
        app.tap(card.findViewById(R.id.button3));
        assertEmailToDeveloper(app.startedActivity());
    }

    private void assertEmailToDeveloper(Intent chooser) {
        assertEquals(Intent.ACTION_CHOOSER, chooser.getAction());
        Intent email = chooser.getParcelableExtra(Intent.EXTRA_INTENT);
        assertEquals(Intent.ACTION_SENDTO, email.getAction());
        assertEquals("mailto", email.getData().getScheme());
        assertEquals(app.string(R.string.app_dev_email), email.getData().getSchemeSpecificPart());
        assertEquals("SJournal", email.getStringExtra(Intent.EXTRA_SUBJECT));
    }
}
