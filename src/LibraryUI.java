package scripts.control;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Label.LabelStyle;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;

public class LibraryUI {

    public enum Category {
        ERRORS("Errors"),
        USERS("Users"),
        NODES("Nodes");

        public final String label;
        Category(String label) { this.label = label; }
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
    private final TextButtonStyle buttonStyle;
    private final LabelStyle titleStyle;
    private final LabelStyle subtitleStyle;
    private final LabelStyle bodyStyle;
    private final Runnable onCloseCallback;

    private final Array<LibraryEntry> allEntries = new Array<>();
    private final Array<Texture> ownedTextures = new Array<>();

    private Table rootTable;
    private Table entryListTable;
    private Image previewImage;
    private Label detailTitle;
    private Label detailSubtitle;
    private Label detailDescription;

    private Texture panelBgTex;
    private Texture cardBgTex;
    private Texture currentIconTex;

    public LibraryUI(Stage uiStage, BitmapFont font, Skin skin, Runnable onCloseCallback) {
        this.uiStage = uiStage;
        this.onCloseCallback = onCloseCallback;

        this.buttonStyle = new TextButtonStyle();
        this.buttonStyle.font = font;

        this.titleStyle = new LabelStyle(font, Color.CYAN);
        this.subtitleStyle = new LabelStyle(font, Color.LIGHT_GRAY);
        this.bodyStyle = new LabelStyle(font, Color.WHITE);

        panelBgTex = createSolidTexture(0.03f, 0.03f, 0.10f, 0.95f);
        cardBgTex = createSolidTexture(0.06f, 0.06f, 0.16f, 0.95f);

        registerDefaultEntries();
        buildUI(skin);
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
        //  ERRORS 
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Syntax Corruption",
                "Threat Level: Low",
                "Disrupts local node packets and slows data transfer until purged.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Memory Leak",
                "Threat Level: High",
                "Consumes bandwidth across linked nodes over time if left unchecked.",
                "src/assets/appIcon.png"
        ));

        //  USERS 
        allEntries.add(new LibraryEntry(
                Category.USERS,
                "Standard Operator",
                "Role: Player Unit",
                "Navigates the network grid, establishes links, and isolates active errors.",
                "src/assets/placeholderUser.png"
        ));

        //  NODES 
        allEntries.add(new LibraryEntry(
                Category.NODES,
                "Relay Node",
                "Type: Infrastructure",
                "Connects adjacent sectors and routes packets across the network.",
                "src/assets/placeholderNode.png"
        ));
    }

    private void buildUI(Skin skin) {
        rootTable = new Table();
        rootTable.setFillParent(true);
        rootTable.pad(60);

        Table container = new Table();
        container.setBackground(new TextureRegionDrawable(new TextureRegion(panelBgTex)));
        container.pad(30);

        Table topBar = new Table();
        TextButton errorsTab = new TextButton("Errors", buttonStyle);
        TextButton usersTab = new TextButton("Users", buttonStyle);
        TextButton nodesTab = new TextButton("Nodes", buttonStyle);
        TextButton backBtn = new TextButton("Back", buttonStyle);

        errorsTab.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) { selectCategory(Category.ERRORS); }
        });
        usersTab.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) { selectCategory(Category.USERS); }
        });
        nodesTab.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) { selectCategory(Category.NODES); }
        });
        backBtn.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) {
                unload();
                if (onCloseCallback != null) onCloseCallback.run();
            }
        });

        topBar.add(errorsTab).width(240).height(80).padRight(20);
        topBar.add(usersTab).width(240).height(80).padRight(20);
        topBar.add(nodesTab).width(240).height(80).expandX().left();
        topBar.add(backBtn).width(200).height(80).right();

        // Left Scrollable Entry List
        entryListTable = new Table();
        entryListTable.top().left();
        ScrollPane listScroll = new ScrollPane(entryListTable, skin);
        listScroll.setFadeScrollBars(false);

        // Right Detail View
        Table detailCard = new Table();
        detailCard.setBackground(new TextureRegionDrawable(new TextureRegion(cardBgTex)));
        detailCard.top().left().pad(30);

        previewImage = new Image();
        detailTitle = new Label("", titleStyle);
        detailSubtitle = new Label("", subtitleStyle);
        detailDescription = new Label("", bodyStyle);
        detailDescription.setWrap(true);
        detailDescription.setAlignment(Align.topLeft);

        detailCard.add(previewImage).size(140, 140).left().padBottom(20).row();
        detailCard.add(detailTitle).left().padBottom(10).row();
        detailCard.add(detailSubtitle).left().padBottom(25).row();
        detailCard.add(detailDescription).grow().top().left();

        container.add(topBar).growX().colspan(2).padBottom(25).row();
        container.add(listScroll).width(480).growY().padRight(25);
        container.add(detailCard).grow();

        rootTable.add(container).grow();
    }

    public void selectCategory(Category category) {
        entryListTable.clearChildren();
        LibraryEntry firstMatch = null;

        for (LibraryEntry entry : allEntries) {
            if (entry.category == category) {
                if (firstMatch == null) firstMatch = entry;

                TextButton itemBtn = new TextButton(entry.title, buttonStyle);
                itemBtn.getLabel().setAlignment(Align.left);
                itemBtn.addListener(new ChangeListener() {
                    @Override
                    public void changed(ChangeEvent event, Actor actor) {
                        showEntryDetails(entry);
                    }
                });
                entryListTable.add(itemBtn).growX().height(80).padBottom(10).row();
            }
        }

        if (firstMatch != null) {
            showEntryDetails(firstMatch);
        } else {
            detailTitle.setText("No Entries");
            detailSubtitle.setText("");
            detailDescription.setText("No entries registered under " + category.label + " yet.");
            previewImage.setDrawable(null);
        }
    }

    private void showEntryDetails(LibraryEntry entry) {
        detailTitle.setText(entry.title);
        detailSubtitle.setText(entry.subtitle);
        detailDescription.setText(entry.description);

        if (currentIconTex != null) {
            currentIconTex.dispose();
            currentIconTex = null;
        }

        if (entry.iconPath != null && Gdx.files.internal(entry.iconPath).exists()) {
            currentIconTex = new Texture(Gdx.files.internal(entry.iconPath));
            previewImage.setDrawable(new TextureRegionDrawable(new TextureRegion(currentIconTex)));
        } else {
            previewImage.setDrawable(null);
        }
    }

    public void load() {
        uiStage.addActor(rootTable);
    }

    public void unload() {
        rootTable.remove();
    }

    public void dispose() {
        if (currentIconTex != null) {
            currentIconTex.dispose();
            currentIconTex = null;
        }
        for (Texture tex : ownedTextures) {
            if (tex != null) tex.dispose();
        }
        ownedTextures.clear();
    }
}