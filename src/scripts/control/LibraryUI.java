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
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane.ScrollPaneStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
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

    private Texture panelBgTex;
    private Texture cardBgTex;
    private Texture currentIconTex;

    public LibraryUI(Stage uiStage, Skin skin, Runnable onCloseCallback) {
        this.uiStage = uiStage;
        this.skin = skin;
        this.onCloseCallback = onCloseCallback;

        panelBgTex = createSolidTexture(0.03f, 0.03f, 0.10f, 0.95f);
        cardBgTex = createSolidTexture(0.06f, 0.06f, 0.16f, 0.95f);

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
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Syntax Corruption",
                "Threat: Low",
                "Disrupts local node packets and slows data transfer until resolved.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.ERRORS,
                "Memory Leak",
                "Threat: High",
                "Consumes bandwidth over time if left unaddressed.",
                "src/assets/appIcon.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.USERS,
                "Operator",
                "Role: Player Unit",
                "Navigates the network, manages nodes, and handles active errors.",
                "src/assets/placeholderUser.png"
        ));
        allEntries.add(new LibraryEntry(
                Category.NODES,
                "Base Node",
                "Type: Network Node",
                "Core node unit in the game network.",
                "src/assets/placeholderNode.png"
        ));
    }

    private void buildUI() {
        BitmapFont font = skin.has("default-font", BitmapFont.class)
                ? skin.getFont("default-font")
                : new BitmapFont();

        LabelStyle titleStyle = new LabelStyle(font, Color.CYAN);
        LabelStyle subtitleStyle = new LabelStyle(font, Color.LIGHT_GRAY);
        LabelStyle bodyStyle = new LabelStyle(font, Color.WHITE);

        rootTable = new Table();
        rootTable.setFillParent(true);
        rootTable.pad(60);

        Table container = new Table();
        container.setBackground(new TextureRegionDrawable(new TextureRegion(panelBgTex)));
        container.pad(30);

        // Top bar: Category buttons + Back button
        Table topBar = new Table();
        TextButton errorsTab = new TextButton("Errors", skin);
        TextButton usersTab = new TextButton("Users", skin);
        TextButton nodesTab = new TextButton("Nodes", skin);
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
        backBtn.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                unload();
                if (onCloseCallback != null) {
                    onCloseCallback.run();
                }
            }
        });

        topBar.add(errorsTab).width(220).height(80).padRight(15);
        topBar.add(usersTab).width(220).height(80).padRight(15);
        topBar.add(nodesTab).width(220).height(80).expandX().left();
        topBar.add(backBtn).width(200).height(80).right();

        // Left list
        entryListTable = new Table();
        entryListTable.top().left();
        ScrollPaneStyle scrollStyle = skin.has("default", ScrollPaneStyle.class)
                ? skin.get(ScrollPaneStyle.class)
                : new ScrollPaneStyle();
        ScrollPane listScroll = new ScrollPane(entryListTable, scrollStyle);
        listScroll.setFadeScrollBars(false);

        // Right detail panel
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
        detailCard.add(detailSubtitle).left().padBottom(20).row();
        detailCard.add(detailDescription).grow().top().left();

        container.add(topBar).growX().colspan(2).padBottom(25).row();
        container.add(listScroll).width(460).growY().padRight(25);
        container.add(detailCard).grow();

        rootTable.add(container).grow();
    }

    public void selectCategory(Category category) {
        entryListTable.clearChildren();
        LibraryEntry firstMatch = null;

        for (LibraryEntry entry : allEntries) {
            if (entry.category == category) {
                if (firstMatch == null) {
                    firstMatch = entry;
                }

                TextButton itemBtn = new TextButton(entry.title, skin);
                itemBtn.getLabel().setAlignment(Align.left);
                itemBtn.addListener(new ChangeListener() {
                    @Override
                    public void changed(ChangeEvent event, Actor actor) {
                        showEntryDetails(entry);
                    }
                });
                entryListTable.add(itemBtn).growX().height(75).padBottom(10).row();
            }
        }

        if (firstMatch != null) {
            showEntryDetails(firstMatch);
        } else {
            detailTitle.setText("No Entries");
            detailSubtitle.setText("");
            detailDescription.setText("No entries under " + category.label + " yet.");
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
        if (!rootTable.hasParent()) {
            uiStage.addActor(rootTable);
        }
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
            if (tex != null) {
                tex.dispose();
            }
        }
        ownedTextures.clear();
    }
}