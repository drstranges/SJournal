package com.drprog.sjournal.e2e;

import android.app.Activity;
import android.app.Fragment;
import android.content.Context;
import android.graphics.Rect;
import android.os.Build;
import android.os.SystemClock;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inspector.WindowInspector;
import android.widget.NumberPicker;
import android.widget.TextView;

import androidx.annotation.RequiresApi;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.ViewInteraction;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankTagHandler;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.rules.ExternalResource;
import org.junit.rules.RuleChain;
import org.junit.rules.TestRule;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.openActionBarOverflowOrOptionsMenu;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anything;
import static org.junit.Assert.assertNotNull;

/**
 * Uses the app on the device the way a teacher does: real taps on the action bar, its overflow
 * menu, the choice panels, the journal's cells and the dialogs; the screen is really rotated.
 * Espresso waits for the app's background work after each step.
 */
final class Teacher extends ExternalResource {

    final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    final UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
    private ActivityScenario<MainActivity> scenario;

    /** The rules of a test: the app's background work watched, then the app itself. */
    TestRule rules() {
        return RuleChain.outerRule(new BackgroundTasksIdling()).around(this);
    }

    @Override
    protected void after() {
        if (scenario != null) scenario.close();
        try {
            device.setOrientationNatural();
            device.unfreezeRotation();
        } catch (android.os.RemoteException ignored) {
        }
    }

    String string(int resId, Object... args) {
        return context.getString(resId, args);
    }

    //============================= The app ========================================================

    Teacher launch() {
        scenario = ActivityScenario.launch(MainActivity.class);
        Espresso.onIdle();
        return this;
    }

    /** The app is closed and opened again. */
    Teacher relaunch() {
        scenario.close();
        return launch();
    }

    /** The app goes to the background (Home) and is opened again from the recent apps. */
    Teacher backgroundAndBack() {
        scenario.moveToState(Lifecycle.State.CREATED);
        scenario.moveToState(Lifecycle.State.RESUMED);
        Espresso.onIdle();
        return this;
    }

    /** The device is turned to landscape, or back. */
    Teacher rotate() {
        try {
            if (device.getDisplayRotation() == 0) device.setOrientationLandscape();
            else device.setOrientationNatural();
        } catch (android.os.RemoteException e) {
            throw new AssertionError(e);
        }
        device.waitForIdle();
        Espresso.onIdle();
        waitForTopWindow();
        return this;
    }

    /**
     * Waits until the dialog, or the activity if there is none, has the focus and has kept it,
     * in one place, for a moment. A dialog shown again after a turn gets the focus a little
     * after it is there: until then Espresso picks the activity's window, and waits in vain for
     * that one to get the focus. A tap right after the dialog got it could still close it.
     */
    private void waitForTopWindow() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        long end = SystemClock.uptimeMillis() + 10_000;
        Rect place = null;
        long since = 0;
        while (place == null || SystemClock.uptimeMillis() - since < 300) {
            if (SystemClock.uptimeMillis() > end) {
                throw new AssertionError("the window on top has no focus, or moves: " + place);
            }
            Rect now = onActivity(Teacher::focusedTopWindow);
            if (now == null || !now.equals(place)) {
                place = now;
                since = SystemClock.uptimeMillis();
            }
            SystemClock.sleep(20);
        }
    }

    /** Where the window on top is on the screen, or null if it has no focus. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private static Rect focusedTopWindow(Activity activity) {
        View main = activity.getWindow().getDecorView();
        View top = main;
        for (View window : WindowInspector.getGlobalWindowViews()) {
            int flags = ((WindowManager.LayoutParams) window.getLayoutParams()).flags;
            if (window == main || (flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0) {
                continue;
            }
            if (top == main || window.hasWindowFocus()) top = window;
        }
        if (!top.hasWindowFocus()) return null;
        int[] at = new int[2];
        top.getLocationOnScreen(at);
        return new Rect(at[0], at[1], at[0] + top.getWidth(), at[1] + top.getHeight());
    }

    /** Runs on the main thread with the activity shown now. */
    <T> T onActivity(java.util.function.Function<MainActivity, T> action) {
        AtomicReference<T> result = new AtomicReference<T>();
        scenario.onActivity(activity -> result.set(action.apply(activity)));
        return result.get();
    }

    boolean isShown(String fragmentTag) {
        Espresso.onIdle();
        return onActivity(activity -> {
            Fragment fragment = activity.getFragmentManager().findFragmentByTag(fragmentTag);
            return fragment != null && fragment.isAdded() && !fragment.isRemoving();
        });
    }

    //============================= Menu ===========================================================

    /**
     * Picks an item of the action bar: its icon if it is shown, otherwise from the overflow
     * menu; {@code path} leads through submenus, e.g. Student, then Add. Items are found by id,
     * so titles the app changes (Semester 2, Rating / Marks) and the device's language don't
     * matter.
     */
    void menu(int... path) {
        Espresso.onIdle();
        int first = path[0];
        if (path.length == 1 && isOnTheActionBar(first)) {
            onView(allOf(withId(first), isDisplayed())).perform(click());
        } else {
            openActionBarOverflowOrOptionsMenu(context);
            for (int itemId : path) {
                onData(menuItem(itemId)).inRoot(isPlatformPopup()).perform(click());
            }
        }
        Espresso.onIdle();
    }

    private boolean isOnTheActionBar(int itemId) {
        try {
            onView(allOf(withId(itemId), isDisplayed())).check((view, e) -> {
                if (e != null) throw e;
            });
            return true;
        } catch (NoMatchingViewException e) {
            return false;
        }
    }

    /** An item of the overflow menu or of a submenu, as their lists hold them. */
    private Matcher<Object> menuItem(int itemId) {
        String name = context.getResources().getResourceEntryName(itemId);
        return new TypeSafeMatcher<Object>() {
            @Override
            protected boolean matchesSafely(Object item) {
                return item instanceof MenuItem && ((MenuItem) item).getItemId() == itemId;
            }

            @Override
            public void describeTo(Description description) {
                description.appendText("menu item " + name);
            }
        };
    }

    /** Makes another semester the group's current one, with the picker of the Semester item. */
    void chooseSemester(int semester) {
        menu(R.id.menu_semester_select);
        onView(isAssignableFrom(NumberPicker.class)).inRoot(isDialog()).perform(new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(NumberPicker.class);
            }

            @Override
            public String getDescription() {
                return "set the picker to " + semester;
            }

            @Override
            public void perform(UiController uiController, View view) {
                ((NumberPicker) view).setValue(semester);
            }
        });
        alertOk();
    }

    //============================= Taps and forms =================================================

    void tap(int viewId) {
        onView(allOf(withId(viewId), isDisplayed())).perform(click());
    }

    /** Taps a tile of the open choice panel: a group, subject, class type, Add, More. */
    void tile(String title) {
        onView(allOf(withId(R.id.titleView), withText(title), isDescendantOfA(withId(R.id.grid1)),
                     isDisplayed()))
                .perform(click());
    }

    /** Taps the first tile of the open choice panel. */
    void tapFirstItemTile() {
        onData(anything()).inAdapterView(allOf(withId(R.id.grid1), isDisplayed())).atPosition(0)
                .perform(click());
    }

    void addTile() {
        tile(string(R.string.dialog_choice_add));
    }

    Teacher type(int editId, String text) {
        onView(allOf(withId(editId), isDisplayed())).perform(scrollIntoView(),
                                                              replaceText(text),
                                                              closeSoftKeyboard());
        return this;
    }

    void ok() {
        onView(allOf(withId(R.id.button_ok), isDisplayed())).perform(scrollIntoView(), click());
    }

    void cancel() {
        onView(allOf(withId(R.id.button_cancel), isDisplayed())).perform(scrollIntoView(), click());
    }

    /** Presses a button of the alert shown: OK, Cancel. */
    void alertButton(int which) {
        onView(withId(which)).inRoot(isDialog()).perform(click());
    }

    void alertOk() {
        alertButton(android.R.id.button1);
    }

    /** Picks an item of the list in the alert shown. */
    void alertItem(String item) {
        onView(withText(item)).inRoot(isDialog()).perform(click());
    }

    /** Types into the edit box of the alert shown, then presses OK. */
    void alertEnter(String text) {
        onView(withId(android.R.id.edit)).inRoot(isDialog()).perform(replaceText(text));
        alertOk();
    }

    void back() {
        Espresso.pressBack();
        Espresso.onIdle();
    }

    //============================= The mark dialog ================================================

    /** Positions in the mark grid: the scale 1..12, then the absence, then "other". */
    static final int ABSENT = 12;
    static final int OTHER_MARK = 13;
    /** Positions in the note grid: + - * ? ! % # @, then "other". */
    static final int PLUS = 0;
    static final int OTHER_NOTE = 8;

    /** Taps a mark of the scale (1..12) in the mark dialog. */
    void giveMark(int mark) {
        markGrid(mark - 1);
    }

    void markGrid(int position) {
        openTab(R.string.mark);
        onData(anything()).inAdapterView(allOf(withId(R.id.gridViewMarks), isDisplayed()))
                .atPosition(position).perform(click());
        Espresso.onIdle();
    }

    /** Opens the Note tab of the mark dialog and taps a symbol. */
    void noteGrid(int position) {
        openTab(R.string.mark_note);
        onData(anything()).inAdapterView(allOf(withId(R.id.gridViewSymbols), isDisplayed()))
                .atPosition(position).perform(click());
        Espresso.onIdle();
    }

    /** On a phone the marks and the notes are on two tabs; on a tablet side by side. */
    private void openTab(int titleRes) {
        try {
            onView(allOf(withText(string(titleRes)), isDescendantOfA(withId(android.R.id.tabs)),
                         isDisplayed())).perform(click());
        } catch (NoMatchingViewException sideBySide) {
            // No tabs
        }
    }

    //============================= The journal ====================================================

    /** "Group  |  Subject  |  Type", over the journal. */
    String topic() {
        return textOf(onView(cell(t -> t.getCeilType() == CeilType.NONE
                && t.getViewId() == R.id.blank_topic)));
    }

    /** The names in the journal's rows, top to bottom. */
    List<String> studentNames() {
        Espresso.onIdle();
        return onActivity(activity -> {
            List<String> names = new ArrayList<String>();
            for (TextView cell : cells(activity, t -> t.getCeilType() == CeilType.STUDENT)) {
                names.add(cell.getText().toString());
            }
            return names;
        });
    }

    /** The columns' headers, left to right. */
    List<String> classHeaders() {
        Espresso.onIdle();
        return onActivity(activity -> {
            List<String> names = new ArrayList<String>();
            for (TextView cell : cells(activity, t -> t.getCeilType() == CeilType.CLASS
                    || t.getCeilType() == CeilType.SUM_ENTRY)) {
                names.add(cell.getText().toString());
            }
            return names;
        });
    }

    int count(CeilType type) {
        Espresso.onIdle();
        return onActivity(activity -> cells(activity, t -> t.getCeilType() == type).size());
    }

    /** The row of the student whose name starts with this last name. */
    Matcher<View> studentCell(String lastName) {
        return cell((t, text) -> t.getCeilType() == CeilType.STUDENT
                && (text + " ").startsWith(lastName + " "));
    }

    /** The column's header with this short title. */
    Matcher<View> classCell(String abbr) {
        // "L1\n01.09": the short title over the date
        return cell((t, text) -> (t.getCeilType() == CeilType.CLASS
                || t.getCeilType() == CeilType.SUM_ENTRY) && abbr.equals(text.split("\n")[0]));
    }

    /** The cell of a student in a column, both found by what the journal shows. */
    Matcher<View> markCell(String lastName, String abbr) {
        long studentId = idOf(studentCell(lastName), true);
        long classId = idOf(classCell(abbr), false);
        return cell(t -> isMarkCell(t.getCeilType())
                && t.getStudentId() != null && t.getStudentId() == studentId
                && t.getClassId() != null && t.getClassId() == classId);
    }

    String mark(String lastName, String abbr) {
        return textOf(onView(markCell(lastName, abbr)));
    }

    CeilType markType(String lastName, String abbr) {
        Matcher<View> cell = markCell(lastName, abbr);
        Espresso.onIdle();
        return onActivity(activity -> {
            for (TextView view : cells(activity, t -> true)) {
                if (cell.matches(view)) return ((BlankTagHandler) view.getTag()).getCeilType();
            }
            throw new AssertionError("no such cell");
        });
    }

    /** Taps a cell of the journal, scrolled to first, as a teacher does. */
    void tapCell(Matcher<View> cell) {
        onView(cell).perform(scrollIntoView(), click());
        Espresso.onIdle();
    }

    /** The number of absent students under a column. */
    String absentCount(String abbr) {
        long classId = idOf(classCell(abbr), false);
        return textOf(onView(cell(t -> t.getCeilType() == CeilType.ABSENT_ROW_CEIL
                && t.getClassId() != null && t.getClassId() == classId)));
    }

    //============================= Final grades ===================================================

    /** The headers of the columns of final grades, left to right. */
    List<String> finalHeaders() {
        Espresso.onIdle();
        return onActivity(activity -> {
            List<String> titles = new ArrayList<String>();
            for (TextView cell : cells(activity, t -> t.getCeilType() == CeilType.FINAL_COLUMN)) {
                titles.add(cell.getText().toString());
            }
            return titles;
        });
    }

    /** The header of the column of final grades with this title. */
    Matcher<View> finalHeader(String title) {
        return cell((t, text) -> t.getCeilType() == CeilType.FINAL_COLUMN && title.equals(text));
    }

    /** The final grade of a student in the column with this title. */
    Matcher<View> gradeCell(String lastName, String title) {
        long studentId = idOf(studentCell(lastName), true);
        String key = tagOf(finalHeader(title)).getKey();
        return cell(t -> t.getCeilType() == CeilType.FINAL
                && t.getStudentId() != null && t.getStudentId() == studentId
                && key.equals(t.getKey()));
    }

    String grade(String lastName, String title) {
        return textOf(onView(gradeCell(lastName, title)));
    }

    /** The grade was set by the teacher, not calculated. */
    boolean isSetByHand(String lastName, String title) {
        return tagOf(gradeCell(lastName, title)).isByHand();
    }

    /** Position of "…", any text, in the grid of a final grade: after the scale 1..12. */
    static final int OTHER_GRADE = 12;

    private BlankTagHandler tagOf(Matcher<View> cell) {
        Espresso.onIdle();
        BlankTagHandler tag = onActivity(activity -> {
            for (TextView view : cells(activity, t -> true)) {
                if (cell.matches(view)) return (BlankTagHandler) view.getTag();
            }
            return null;
        });
        assertNotNull("in the journal: " + cell, tag);
        return tag;
    }

    Matcher<View> firstCell(CeilType type) {
        return new TypeSafeMatcher<View>() {
            private View first;

            @Override
            protected boolean matchesSafely(View view) {
                if (first == null) {
                    List<TextView> found = new ArrayList<TextView>();
                    collect(view.getRootView(), t -> t.getCeilType() == type, found);
                    if (!found.isEmpty()) first = found.get(0);
                }
                return view == first;
            }

            @Override
            public void describeTo(Description description) {
                description.appendText("the first " + type + " cell");
            }
        };
    }

    private long idOf(Matcher<View> cell, boolean student) {
        Espresso.onIdle();
        Long id = onActivity(activity -> {
            for (TextView view : cells(activity, t -> true)) {
                if (cell.matches(view)) {
                    BlankTagHandler tag = (BlankTagHandler) view.getTag();
                    return student ? tag.getStudentId() : tag.getClassId();
                }
            }
            return null;
        });
        assertNotNull("in the journal: " + cell, id);
        return id;
    }

    private static boolean isMarkCell(CeilType type) {
        return type == CeilType.NO_MARK || type == CeilType.MARK || type == CeilType.SYMBOL
                || type == CeilType.ABSENT;
    }

    interface TagMatch {
        boolean matches(BlankTagHandler tag);
    }

    /** Matches a cell by its tag and the text it shows. */
    interface CellMatch {
        boolean matches(BlankTagHandler tag, String text);
    }

    static Matcher<View> cell(TagMatch match) {
        return cell((tag, text) -> match.matches(tag));
    }

    static Matcher<View> cell(CellMatch match) {
        return new TypeSafeMatcher<View>() {
            @Override
            protected boolean matchesSafely(View view) {
                return view instanceof TextView && view.getTag() instanceof BlankTagHandler
                        && match.matches((BlankTagHandler) view.getTag(),
                                         ((TextView) view).getText().toString());
            }

            @Override
            public void describeTo(Description description) {
                description.appendText("a cell of the journal");
            }
        };
    }

    private static List<TextView> cells(Activity activity, TagMatch match) {
        List<TextView> found = new ArrayList<TextView>();
        View blank = activity.findViewById(R.id.blankLayout);
        if (blank != null) collect(blank, match, found);
        return found;
    }

    private static void collect(View view, TagMatch match, List<TextView> found) {
        if (view instanceof TextView && view.getTag() instanceof BlankTagHandler
                && match.matches((BlankTagHandler) view.getTag())) {
            found.add((TextView) view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collect(group.getChildAt(i), match, found);
            }
        }
    }

    //============================= View actions ===================================================

    static String textOf(ViewInteraction view) {
        AtomicReference<String> text = new AtomicReference<String>();
        view.perform(new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(TextView.class);
            }

            @Override
            public String getDescription() {
                return "read the text";
            }

            @Override
            public void perform(UiController uiController, View v) {
                text.set(((TextView) v).getText().toString());
            }
        });
        return text.get();
    }

    /**
     * Scrolls the journal (or a form) so the view is on the screen, through all the scroll views
     * it is in; unlike Espresso's scrollTo() it works outside of them too.
     */
    static ViewAction scrollIntoView() {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(View.class);
            }

            @Override
            public String getDescription() {
                return "scroll into view";
            }

            @Override
            public void perform(UiController uiController, View view) {
                view.requestRectangleOnScreen(new Rect(0, 0, view.getWidth(), view.getHeight()),
                                              true);
                uiController.loopMainThreadUntilIdle();
            }
        };
    }
}
