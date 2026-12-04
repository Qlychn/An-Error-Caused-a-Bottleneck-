package scripts.control;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Label.LabelStyle;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane.ScrollPaneStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Scaling;

import java.util.HashMap;
import java.util.Map;

public class LibraryUI {

    public enum Category {
        ERRORS("Errors"),
        USERS("Users"),
        NODES("Nodes"),
        DATA_BLOCKS("Data Blocks"),
        CONNECTIONS("Connections");

        public final String label;

        Category(String label) {
            this.label = label;
        }
    }

    public static class LibraryEntry {
        public final Category category;
        public final String title;
        public final String subtitle;
        public final String description;
        public final String iconPath;

        public LibraryEntry(Category category, String title, String subtitle, String description, String iconPath) {
            this.category = category;
            this.title = title;
            this.subtitle = subtitle;
            this.description = description;
            this.iconPath = iconPath;
        }
    }

    private final Stage uiStage;
    private final Skin skin;
    private final Runnable onCloseCallback;

    private final Array<LibraryEntry> allEntries = new Array<>();
    private final Array<Texture> ownedTextures = new Array<>();

    private Table rootTable;
    private Table entryListTable;
    private Image previewImage;
    private Label detailTitle;
    private Label detailSubtitle;
    private Label detailDescription;

    private ScrollPane listScroll;
    private ScrollPane descScroll;
    private ButtonGroup<TextButton> entryGroup;

    private Texture panelBgTex;
    private Texture cardBgTex;
    private final Map<String, Texture> iconCache = new HashMap<>();

    // The skin font is shared by every button in the game and this screen has always left it at 1.5, so that
    // stays the base. Label sizes below are multipliers on top of it (set per label, not on the shared font).
    private static final float BASE_FONT_SCALE = 1.5f;
    private static final float TEXT_SIZE_MULT = 1.5f; // size of the detail text on the right (1 = original size)
    private static final float TITLE_SCALE = TEXT_SIZE_MULT * 2.0f / BASE_FONT_SCALE;
    private static final float SUBTITLE_SCALE = TEXT_SIZE_MULT * 1.3f / BASE_FONT_SCALE;
    private static final float BODY_SCALE = TEXT_SIZE_MULT * 1.5f / BASE_FONT_SCALE;
    private static final float LIST_SCALE = 1.0f; // entry list on the left: original size

    // Layout
    private static final float LIST_WIDTH_FRAC = 0.36f;  // share of the panel width given to the entry list
    private static final float LIST_MIN_BUTTON_HEIGHT = 95f;

    public LibraryUI(Stage uiStage, Skin skin, Runnable onCloseCallback) {
        this.uiStage = uiStage;
        this.skin = skin;
        this.onCloseCallback = onCloseCallback;

        panelBgTex = createSolidTexture(0.03f, 0.03f, 0.10f, 0.9f);
        cardBgTex = createSolidTexture(0.06f, 0.06f, 0.16f, 0.9f);

        registerDefaultEntries();
        buildUI();
        selectCategory(Category.ERRORS);
    }

    private Texture createSolidTexture(float r, float g, float b, float a) {
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(r, g, b, a);
        pm.fill();
        Texture tex = new Texture(pm);
        pm.dispose();
        ownedTextures.add(tex);
        return tex;
    }

    private void registerDefaultEntries() {
        // ============ ERRORS ============
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Divide by Zero",
                "ArithmeticException - Threat: Medium",
                "Crash: dividing by zero causes an ArithmeticException.\n" +
                "Fix: check the divisor is not zero before dividing, or wrap the division in try-catch.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Unreachable Catch Block",
                "Compile error - Threat: High",
                "A catch block for a specific exception is placed after a general one, so it can never be reached.\n" +
                "Fix: put specific catch blocks before general ones, or remove the general catch.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Custom Exception Not Throwable",
                "Compile error - Threat: Medium",
                "A custom exception class does not extend Exception or Throwable, so it cannot be thrown.\n" +
                "Fix: extend Exception (or RuntimeException) in the class declaration.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Scanner Resource Leak",
                "Resource leak - Threat: Low",
                "A Scanner is not closed when an exception is thrown, leaking the resource.\n" +
                "Fix: close the Scanner in a finally block or use try-with-resources.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Uncaught IllegalArgumentException",
                "Runtime crash - Threat: High",
                "A method throws an IllegalArgumentException that is not caught, crashing the program.\n" +
                "Fix: wrap the call in try-catch or validate arguments before calling.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Array Index Out of Bounds",
                "ArrayIndexOutOfBoundsException - Threat: Medium",
                "A loop uses <= array.length instead of < array.length, accessing one past the end.\n" +
                "Fix: use i < array.length, or make the array one element larger.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Wrong Catch for NumberFormatException",
                "Runtime crash - Threat: Medium",
                "A NumberFormatException is caught as NullPointerException, so it is never handled.\n" +
                "Fix: catch NumberFormatException, or validate the input before parsing.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Wrapped Exception Loses Cause",
                "Debugging issue - Threat: Low",
                "An IOException is caught and re-thrown as RuntimeException without passing the original cause.\n" +
                "Fix: pass the original exception as the cause: new RuntimeException(\"msg\", e).",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Pass by Value",
                "Logic bug - Threat: Low",
                "A primitive parameter is modified inside a method, but the change does not affect the caller.\n" +
                "Fix: return the new value and assign it, or pass an array/object wrapper.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Array Reference Alias",
                "Logic bug - Threat: Medium",
                "Assigning one array variable to another copies the reference, not the data. Both point to the same array.\n" +
                "Fix: copy the data with Arrays.copyOf() or clone().",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "2D Grid Wrong Length",
                "Logic bug - Threat: Medium",
                "The inner loop uses grid.length (row count) instead of grid[r].length (column count), leaving columns unfilled.\n" +
                "Fix: use grid[r].length or grid[0].length for the inner loop bound.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Binary Search on Unsorted Array",
                "Wrong result - Threat: Low",
                "Arrays.binarySearch() is called on an unsorted array, returning an incorrect index.\n" +
                "Fix: sort the array first, or use a linear search instead.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "length vs length()",
                "Compile error - Threat: Medium",
                "Arrays use .length (field, no parens) while Strings use .length() (method). Mixing them causes compile errors.\n" +
                "Fix: names.length (no parens), s.length() (with parens).",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Null Array Element",
                "NullPointerException - Threat: Medium",
                "An array element is null (e.g. new String[3]) and a method is called on it.\n" +
                "Fix: null-check before use, or assign a value to the element first.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Static vs Instance Method Call",
                "Compile error - Threat: Medium",
                "An instance method is called on the class name (Util.twice(4)) without creating an object.\n" +
                "Fix: call it on a new Util() instance, or make the method static.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Overload by Return Type Only",
                "Compile error - Threat: Low",
                "Two methods have the same name and parameters but different return types, which Java does not allow.\n" +
                "Fix: change the parameter list or rename one of the methods.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Public Field Exposure",
                "Encapsulation bug - Threat: Low",
                "A public field can be set to invalid values (e.g. negative price) from outside the class.\n" +
                "Fix: make the field private and add a validating setter.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "this Parameter Shadowing",
                "Logic bug - Threat: Low",
                "A constructor parameter has the same name as a field, so the assignment does nothing to the field.\n" +
                "Fix: use this.fieldName = parameterName, or rename the parameter.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Constructor with void Return",
                "Compile error - Threat: High",
                "A constructor is declared with a return type (void), making it a regular method instead.\n" +
                "Fix: remove the return type so it is a real constructor.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "this() Must Be First",
                "Compile error - Threat: Low",
                "A constructor calls this(...) but it is not the first statement in the constructor body.\n" +
                "Fix: move this(...) to line 1, or remove the statements before it.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Default Constructor Gone",
                "Compile error - Threat: Medium",
                "A class defines a parameterized constructor, so Java no longer supplies a no-arg constructor.\n" +
                "Fix: add a no-arg constructor, or pass arguments when calling new.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Instance Counter Not Static",
                "Logic bug - Threat: Low",
                "A counter field is instance-level, so every object starts its count at 1 instead of tracking the total.\n" +
                "Fix: make the counter static so all instances share one value.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Getter Leaks Internal Array",
                "Encapsulation bug - Threat: Low",
                "A getter returns the internal array reference, letting callers modify private data.\n" +
                "Fix: return a clone of the array, or return an unmodifiable list.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Setter Without Validation",
                "Data integrity bug - Threat: Low",
                "A setter accepts any value, including invalid ones like a negative price.\n" +
                "Fix: reject invalid values in the setter, or throw IllegalArgumentException.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Private Field Access",
                "Compile error - Threat: High",
                "Code outside the class tries to read a private field directly.\n" +
                "Fix: add a public getter, or change private to protected/public.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Missing toString()",
                "Debug output issue - Threat: Low",
                "Printing an object shows something like HotelRoom@1b6d3586 instead of useful info.\n" +
                "Fix: override toString() to return a meaningful description.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Missing super() Call",
                "Compile error - Threat: High",
                "A subclass constructor does not call super(...) when the parent has no default constructor.\n" +
                "Fix: call super(number) in the subclass, or add a no-arg constructor to the parent.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Final Method Override",
                "Compile error - Threat: Medium",
                "A subclass tries to override a method declared final in the parent class.\n" +
                "Fix: remove final from the parent method, or remove the override in the subclass.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Private Field in Subclass",
                "Compile error - Threat: High",
                "A subclass tries to access a private field inherited from its parent class.\n" +
                "Fix: make the field protected, or add a public/protected getter in the parent.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Extends Two Classes",
                "Compile error - Threat: High",
                "Java does not allow a class to extend more than one class.\n" +
                "Fix: extend only one class, or make the second one an interface.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "NullPointerException on Login",
                "Runtime crash - Threat: Medium",
                "Calling a method on a possibly-null reference (e.g. user.getName() returning null) crashes.\n" +
                "Fix: check for null before use, or default to a safe value like \"guest\".",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Off-by-One Loop",
                "ArrayIndexOutOfBoundsException - Threat: Medium",
                "A loop uses <= array.length, reading one element past the end of the array.\n" +
                "Fix: change <= to <, or use a for-each loop.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Code Redundancy",
                "Maintainability issue - Threat: Low",
                "The same calculation is repeated across multiple methods instead of being shared.\n" +
                "Fix: extract one shared method, or move the constant into a named constant field.",
                "src/assets/appIcon.png"
        ));

        // ============ USERS ============
        allEntries.add(new LibraryEntry(
                Category.USERS,
                "Standard User",
                "Role: Basic Unit",
                "The default user type. Gains a 1.25x score multiplier when offboarded.\n" +
                "Assigned by the Validator after processing time.",
                "src/assets/placeholderUser.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.USERS,
                "Verified User",
                "Role: Trusted Unit",
                "A validated user with a 1.5x score multiplier, but slightly faster patience loss.\n" +
                "Assigned by the Validator; worth more points when offboarded.",
                "src/assets/placeholderUser.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.USERS,
                "Quarantined User",
                "Role: Risky Unit",
                "A validated user with a 2.0 error-cause rate and no score bonus.\n" +
                "Keep quarantined users away from critical nodes to avoid errors.",
                "src/assets/placeholderUser.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.USERS,
                "Free User",
                "Role: Unassigned",
                "Spawns at the edge of the stage and drifts toward Onboarding nodes.\n" +
                "Must be collected before it can be processed through your network.",
                "src/assets/placeholderUser.png"
        ));

        // ============ NODES ============
        allEntries.add(new LibraryEntry(
                Category.NODES,
                "Onboarding Node",
                "Type: Collector",
                "Collects free users from the world and pulls them into the node.\n" +
                "Has a collection radius and a user capacity. Right-click to see its range.",
                "src/assets/Onboarding.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.NODES,
                "Offboarding Node",
                "Type: Exit",
                "Removes users from the network and awards points based on their score multiplier.\n" +
                "Tracks completed users, score sum, and verified count.",
                "src/assets/Offboarding.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.NODES,
                "Router Node",
                "Type: Distributor",
                "Routes users and data blocks along connections.\n" +
                "Modes: EVEN (sends to all connections) or SPECIFIC (filter per connection).\n" +
                "Right-click to toggle mode; click a connection to set its filter.",
                "src/assets/Router.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.NODES,
                "Validator Node",
                "Type: Classifier",
                "Validates users over time into Standard, Verified, or Quarantined types.\n" +
                "Standard: small patience gain. Verified: bonus points, faster patience drain.\n" +
                "Quarantined: higher error chance. Only validated users can be sent onward.",
                "src/assets/Validator.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.NODES,
                "Service Node",
                "Type: Converter",
                "Converts special users (Standard/Verified/Quarantined) into a chosen type.\n" +
                "Right-click to pick a target type; special users entering are slowly converted.",
                "src/assets/ServiceNode.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.NODES,
                "Tower Node",
                "Type: Puller",
                "Pulls users or nodes toward itself from a large radius.\n" +
                "Modes: USERS (bursts users toward it) or NODES (slides nodes closer).\n" +
                "Has a switch cooldown between mode changes.",
                "src/assets/Tower.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.NODES,
                "Monitor Node",
                "Type: Stabilizer",
                "Adds a stability bonus (+25%) to every other node inside its range.\n" +
                "Higher stability reduces the chance of errors when users enter nodes.\n" +
                "Right-click to see all nodes' base and effective stability.",
                "src/assets/Monitor.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.NODES,
                "Extract Node",
                "Type: Processor",
                "Extracts data blocks from users over time.\n" +
                "Each extracted user spawns a data block and costs points.\n" +
                "Only extracted users can be sent onward from this node.",
                "src/assets/Extract.png"
        ));

        // ============ DATA BLOCKS ============
        allEntries.add(new LibraryEntry(
                Category.DATA_BLOCKS,
                "Data Block",
                "Type: Efficiency Boost",
                "Spawned by ExtractNode when a user is fully extracted.\n" +
                "Travels along connections to a target node and boosts its efficiency.\n" +
                "Size is scaled to the extract node; boost amount is configurable.",
                "src/assets/DataBlock.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.DATA_BLOCKS,
                "Data Block Transit",
                "Type: In Transit",
                "A data block moves along a connection from its source to its target node.\n" +
                "Routers can filter connections to allow or block data blocks in SPECIFIC mode.\n" +
                "When it arrives, it applies its efficiency boost to the target node.",
                "src/assets/DataBlock.png"
        ));

        // ============ CONNECTIONS ============
        allEntries.add(new LibraryEntry(
                Category.CONNECTIONS,
                "Connection",
                "Type: Link",
                "A directed link from one node to another. Users travel from -> to.\n" +
                "Can be made bidirectional so users travel both ways.\n" +
                "Click a node, then click another to connect them; right-click to cancel.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.CONNECTIONS,
                "Connection Filter",
                "Type: Router Control",
                "When a Router is in SPECIFIC mode, each connection gets a filter:\n" +
                "USER (only users pass), DATA_BLOCK (only data blocks pass), or none (both pass).\n" +
                "Click a connection attached to the router to toggle its filter badge.",
                "src/assets/appIcon.png"
        ));
    }

    private void buildUI() {
        BitmapFont font = skin.has("default-font", BitmapFont.class)
                ? skin.getFont("default-font")
                : new BitmapFont();
        font.getData().setScale(BASE_FONT_SCALE);

        LabelStyle titleStyle = new LabelStyle(font, Color.CYAN);
        LabelStyle subtitleStyle = new LabelStyle(font, Color.LIGHT_GRAY);
        LabelStyle bodyStyle = new LabelStyle(font, Color.WHITE);

        rootTable = new Table();
        rootTable.setFillParent(true);
        rootTable.pad(40);

        Table container = new Table();
        container.setBackground(new TextureRegionDrawable(new TextureRegion(panelBgTex)));
        container.pad(30);

        // Top bar: category tabs share the width evenly, so long labels never overflow a fixed 200px button
        Table topBar = new Table();
        TextButton errorsTab = new TextButton("Errors", skin);
        TextButton usersTab = new TextButton("Users", skin);
        TextButton nodesTab = new TextButton("Nodes", skin);
        TextButton dataTab = new TextButton("Data Blocks", skin);
        TextButton connTab = new TextButton("Connections", skin);
        TextButton backBtn = new TextButton("Back", skin);

        errorsTab.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                selectCategory(Category.ERRORS);
            }
        });
        usersTab.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                selectCategory(Category.USERS);
            }
        });
        nodesTab.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                selectCategory(Category.NODES);
            }
        });
        dataTab.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                selectCategory(Category.DATA_BLOCKS);
            }
        });
        connTab.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                selectCategory(Category.CONNECTIONS);
            }
        });
        backBtn.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                unload();
                if (onCloseCallback != null) {
                    onCloseCallback.run();
                }
            }
        });

        float tabH = 90f;
        topBar.add(errorsTab).growX().uniformX().height(tabH).padRight(12);
        topBar.add(usersTab).growX().uniformX().height(tabH).padRight(12);
        topBar.add(nodesTab).growX().uniformX().height(tabH).padRight(12);
        topBar.add(dataTab).growX().uniformX().height(tabH).padRight(12);
        topBar.add(connTab).growX().uniformX().height(tabH).padRight(40);
        topBar.add(backBtn).growX().uniformX().height(tabH);

        // Left list: no sideways scrolling, so the buttons always fill the column and long titles wrap
        entryListTable = new Table();
        entryListTable.top().left();
        ScrollPaneStyle scrollStyle = skin.has("default", ScrollPaneStyle.class)
                ? skin.get(ScrollPaneStyle.class)
                : new ScrollPaneStyle();
        listScroll = new ScrollPane(entryListTable, scrollStyle);
        listScroll.setFadeScrollBars(false);
        listScroll.setFlickScroll(false);          // dragging would fight with clicking the buttons
        listScroll.setScrollingDisabled(true, false);
        listScroll.setOverscroll(false, false);

        // Right detail panel
        Table detailCard = new Table();
        detailCard.setBackground(new TextureRegionDrawable(new TextureRegion(cardBgTex)));
        detailCard.top().left().pad(30);

        previewImage = new Image();
        previewImage.setScaling(Scaling.fit);
        detailTitle = new Label("", titleStyle);
        detailTitle.setFontScale(TITLE_SCALE);
        detailTitle.setWrap(true);
        detailSubtitle = new Label("", subtitleStyle);
        detailSubtitle.setFontScale(SUBTITLE_SCALE);
        detailSubtitle.setWrap(true);
        detailDescription = new Label("", bodyStyle);
        detailDescription.setFontScale(BODY_SCALE);
        detailDescription.setWrap(true);
        detailDescription.setAlignment(Align.topLeft);

        // The description sits in a table inside a vertical-only scroll pane, so the text always wraps to the
        // pane's real width (a label with a fixed 420px width was what squeezed long entries into a thin column).
        Table descContent = new Table();
        descContent.top().left();
        descContent.add(detailDescription).growX().top().left().padRight(12);
        descScroll = new ScrollPane(descContent, scrollStyle);
        descScroll.setFadeScrollBars(false);
        descScroll.setFlickScroll(false);
        descScroll.setScrollingDisabled(true, false);
        descScroll.setOverscroll(false, false);

        detailCard.add(previewImage).size(160, 160).left().padBottom(24).row();
        detailCard.add(detailTitle).growX().left().padBottom(12).row();
        detailCard.add(detailSubtitle).growX().left().padBottom(24).row();
        detailCard.add(descScroll).grow().top().left();

        // Mouse wheel scrolls whichever pane the cursor is over
        addScrollFocusOnHover(listScroll);
        addScrollFocusOnHover(descScroll);

        container.add(topBar).growX().colspan(2).padBottom(30).row();
        container.add(listScroll).width(Value.percentWidth(LIST_WIDTH_FRAC, container)).growY().padRight(30);
        container.add(detailCard).grow();

        rootTable.add(container).grow();
    }

    private void addScrollFocusOnHover(final ScrollPane pane) {
        pane.addListener(new InputListener() {
            @Override
            public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                if (pane.getStage() != null) pane.getStage().setScrollFocus(pane);
            }

            @Override
            public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
                if (pane.getStage() != null && pane.getStage().getScrollFocus() == pane) {
                    pane.getStage().setScrollFocus(null);
                }
            }
        });
    }

    public void selectCategory(Category category) {
        entryListTable.clearChildren();
        entryGroup = new ButtonGroup<>();
        entryGroup.setMaxCheckCount(1);
        entryGroup.setMinCheckCount(1); // clicking the selected entry keeps it selected
        LibraryEntry firstMatch = null;
        TextButton firstButton = null;

        for (LibraryEntry entry : allEntries) {
            if (entry.category == category) {
                TextButton itemBtn = new TextButton(entry.title, skin);
                // Wrap long titles inside the button instead of clipping them, and let the button grow to fit
                itemBtn.getLabel().setWrap(true);
                itemBtn.getLabel().setFontScale(LIST_SCALE);
                itemBtn.getLabel().setAlignment(Align.left);
                itemBtn.getLabelCell().growX();
                itemBtn.pad(16, 24, 16, 24);
                itemBtn.addListener(new ChangeListener() {
                    @Override
                    public void changed(ChangeEvent event, Actor actor) {
                        if (((TextButton) actor).isChecked()) showEntryDetails(entry);
                    }
                });
                entryGroup.add(itemBtn);
                entryListTable.add(itemBtn).growX().minHeight(LIST_MIN_BUTTON_HEIGHT).padBottom(14).row();

                if (firstMatch == null) {
                    firstMatch = entry;
                    firstButton = itemBtn;
                }
            }
        }

        listScroll.setScrollY(0f);
        listScroll.layout();

        if (firstMatch != null) {
            firstButton.setProgrammaticChangeEvents(false);
            firstButton.setChecked(true); // highlights the entry being shown
            firstButton.setProgrammaticChangeEvents(true);
            showEntryDetails(firstMatch);
        } else {
            detailTitle.setText("No Entries");
            detailSubtitle.setText("");
            detailDescription.setText("No entries under " + category.label + " yet.");
            previewImage.setDrawable(null);
            descScroll.setScrollY(0f);
        }
    }

    private void showEntryDetails(LibraryEntry entry) {
        detailTitle.setText(entry.title);
        detailSubtitle.setText(entry.subtitle);
        detailDescription.setText(entry.description);
        descScroll.setScrollY(0f); // a new entry starts at the top of its text

        Texture icon = loadIcon(entry.iconPath);
        previewImage.setDrawable(icon != null ? new TextureRegionDrawable(new TextureRegion(icon)) : null);
    }

    // Icons are loaded once and reused, instead of reloading a texture on every click
    private Texture loadIcon(String path) {
        if (path == null || !Gdx.files.internal(path).exists()) {
            path = "src/assets/placeholderNode.png";
        }
        Texture tex = iconCache.get(path);
        if (tex == null && Gdx.files.internal(path).exists()) {
            tex = new Texture(Gdx.files.internal(path));
            iconCache.put(path, tex);
        }
        return tex;
    }

    public void load() {
        if (!rootTable.hasParent()) {
            uiStage.addActor(rootTable);
        }
    }

    public void unload() {
        rootTable.remove();
    }

    public void dispose() {
        for (Texture tex : iconCache.values()) {
            if (tex != null) tex.dispose();
        }
        iconCache.clear();
        for (Texture tex : ownedTextures) {
            if (tex != null) {
                tex.dispose();
            }
        }
        ownedTextures.clear();
    }
}
