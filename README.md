[![An Error Caused a Bottleneck banner](src/assets/gitassets/banner.svg)](src/assets/gitassets/banner.svg)

# 𖢥 ⌇ An Error Caused a Bottleneck 

A Java game built with **libGDX** where you route simulated user traffic across network nodes while diagnosing and fixing Java and OOP errors before load spikes and bottlenecks drag down your system rating.

> **Note:** This is a school project made for **OOP 101 (CS-2102)** by Team 5, **Loafcode**.

## ⋆⟢  Features

- ── .✦ **Node-based traffic routing** – Place Onboarding, Router, Validator, Service, Monitor, Tower, Extract, and Offboarding nodes, link them with connections, and send users from one end of the network to the other.
- ── .✦ **Java and OOP debugging challenges** – When a node breaks, a question pops up with real buggy Java code. Pick the right fix (you only get 2 picks) to restore the node's efficiency. Topics include exceptions, methods and arrays, classes, and inheritance.
- ── .✦ **Efficiency and score system** – Errors drop a node's efficiency, correct answers earn it back, and satisfied users earn points. Deleting nodes and losing users costs you.
- ── .✦ **Stage select with a tutorial** – A guided tutorial, Stage 1 (Onboarding to Offboarding), Stage 2 (Score Challenge), Stage 3 (Verified Only), a Router and Validator practice stage, and a free-play Sandbox, all with cutscene dialogue.
- ── .✦ **Save & Load** – High scores, best clear times, and played or cleared status are saved for every stage, so your progress is still there the next time you open the game.
- ── .✦ **Music & SFX** – Separate music tracks for the menu, stages, and sandbox, plus sound effects for placing and deleting nodes, spawning users, and errors starting or being solved. Master, music, and SFX volumes can be changed in Options.

- ── .✦ **In-game Library** – Browse entries for Errors, Users, and Nodes from the main menu.
## ╰┈➤ Getting Started

Follow the steps below to get a local copy of **An Error Caused a Bottleneck** up and running.

### 📑 ➤ Prerequisites

| Tool | Version | Check with |
| ---- | ------- | ---------- |
| ☕ **JDK** | 17 or higher | `java -version` |
| 📦 **Apache Maven** | 3.8+ (recommended) | `mvn -version` |

> Maven downloads libGDX and the other libraries automatically on the first run, so you need an internet connection once.

### 📥 ⌇ Installation

```
git clone https://github.com/Qlychn/An-Error-Caused-a-Bottleneck-.git
cd An-Error-Caused-a-Bottleneck-
```

### ▶︎ ⌇ Run the Game

Works the same on Windows (`cmd.exe` / PowerShell), macOS, and Linux:

```
mvn compile exec:java
```

#### ▶︎ ⌇ Clean Build (if something looks stale)

```
mvn clean compile exec:java
```

## ❯❯❯❯ Sample Gameplay

| [![Main Menu](src/assets/gitassets/MainScreen.png)](src/assets/gitassets/MainScreen.png)<br>**Main Menu** | [![Gameplay](src/assets/gitassets/Gameplay.png)](src/assets/gitassets/Gameplay.png)<br>**Gameplay** |
| :---: | :---: |
| [![Stage Cleared](src/assets/gitassets/StageClear.png)](src/assets/gitassets/StageClear.png)<br>**Stage Cleared** | [![Time's Up](src/assets/gitassets/Failed.png)](src/assets/gitassets/Failed.png)<br>**Time's Up** |

## 🕹️ ⌇ Controls

| Input | Action |
| ----- | ------ |
| `1` `2` `3` `4` `Q` `W` `E` `R` | Pick a node from the node bar (Onboarding, Router, Monitor, Validator, Service, Tower, Extract, Offboarding) |
| `Left Click` | Place the picked node, click a node to start and finish a connection, or click a connection line to open its options |
| `Left Click + Drag` | Pan the camera |
| `Mouse Wheel` | Zoom in and out |
| `Hold Left Click` on a node (2 sec) | Move that node (it has a cooldown afterwards) |
| `Right Click` on a node | Open or close the node's overlay (users, efficiency, and warning button) |
| `Hold Right Click` on a node (2 sec) | Delete that node |
| `Right Click` on a connection | Remove that connection |
| `Right Click` anywhere else | Cancel the picked node or the pending connection |
| `A` | Show or hide the node bar |
| `Esc` | Pause menu |
| `Space` / `Enter` / `Left Click` | Advance cutscene dialogue |

## ☕ ⌇ Java and OOP Concepts Used

| Concept | Where it is used |
| ------- | ---------------- |
| 🧩 **Classes and Objects** | `Node`, `User`, `Connection`, `Question`, `GameStage`, and `CutsceneBuilder` model the game world. Every node, user, link, and question on screen is an object of one of these. |
| 🩹 **Encapsulation** | Fields are `private` and reached through getters and setters. For example, `MonitorNode` clamps its radius and stability bonus in the setters, and `SaveData` keeps its preferences file private behind static methods. |
| 🧬 **Inheritance** | The abstract `Node` is extended by `OnboardingNode`, `OffboardingNode`, `RouterNode`, `ValidatorNode`, `ServiceNode`, `MonitorNode`, `TowerNode`, and `ExtractNode`. `GameStage` is extended by `TutorialStage`, `testStage1`, `Stage2`, `Stage3`, `SandboxStage`, `MenuDemoStage`, and `RouterValidatorPractice`. |
| 🎭 **Polymorphism** | Subclasses override hooks such as `drawOverlayExtras()`, `drawRangeOverlay()`, `setupDefaultBarAndLimits()`, and `startStage()`, so the game can update and draw every node or stage through its parent type. Nodes also have overloaded constructors. |
| 🪄 **Abstraction** | `Node` is an `abstract` class, and the nested interfaces `TowerNode.Puller` and `StagePauseController.StagePauseCallbacks` hide how the stage or game actually does the work. |
| 🚨 **Exception Handling** | `Question` throws `IllegalArgumentException` for bad question files and catches `JSONException`, so one broken `.json` is skipped with a console message instead of crashing the game. `Node` and `AudioManager` also wrap risky loading in `try/catch`. |
| 🗃️ **Collections / Data Handling** | `HashMap` (router filters, extraction progress), `ArrayList` (incoming users), `Set` / `WeakHashMap` (extracted users), and libGDX `Array` (nodes, users, cutscenes). Questions are loaded from JSON with `org.json`. |

## 🛠️ ⌇ Built With

| Technology | Purpose |
| ---------- | ------- |
| ☕ **Java 17** | Main language |
| 📦 **Maven** | Build and dependency management |
| 🎮 **libGDX 1.12.1** (LWJGL3 desktop backend) | Game framework: rendering, input, audio |
| 🧾 **org.json** | Reading and writing JSON data |

## 📊 ⌇ UML Diagram

```mermaid
%% Generated by https://gitdiagram.com/qlychn/an-error-caused-a-bottleneck-
flowchart TD

subgraph group_runtime["Game Runtime"]
  node_launcher["Desktop Launcher<br/>[Main.java]"]
  node_game["Game Loop<br/>[Game.java]"]
  node_settings["Game Settings<br/>[GameSettings.java]"]
  node_save["Save Data<br/>[SaveData.java]"]
  node_audio["Audio Manager<br/>[AudioManager.java]"]
end

subgraph group_screens["Menus And Controls"]
  node_menu["Main Menu<br/>[MainMenuUI.java]"]
  node_stage_select["Stage Select<br/>[StageSelectUI.java]"]
  node_library["Content Library<br/>[LibraryUI.java]"]
  node_ingame_ui["In-Game UI<br/>[InGameUI.java]"]
  node_input["Input Handler<br/>[InputHandler.java]"]
  node_camera["Camera Controls<br/>[CamControls.java]"]
  node_pause["Pause Controller"]
  node_results["Stage Results"]
end

subgraph group_gameplay["Traffic Gameplay"]
  node_stage_builder["Stage Builder<br/>[GameStage.java]"]
  node_node_family["Network Nodes"]
  node_connection["Connections<br/>[Connection.java]"]
  node_user["Simulated Users<br/>[User.java]"]
  node_question["Error Questions<br/>[Question.java]"]
  node_node_support["Node Question UI<br/>[NodeSupport.java]"]
end

subgraph group_content["Stages And Content"]
  node_cutscene["Cutscene Builder"]
  node_tutorial["Tutorial Stage<br/>[TutorialStage.java]"]
  node_stage_content["Game Stages"]
  node_question_bank["Question Content"]
end

node_player(("Player"))

node_player -->|"starts"| node_launcher
node_launcher -->|"launches"| node_game
node_game -->|"creates"| node_menu
node_game -->|"creates"| node_ingame_ui
node_game -->|"registers"| node_input
node_game -->|"uses"| node_camera
node_game -->|"uses"| node_pause
node_game -->|"uses"| node_results
node_game -->|"starts"| node_stage_builder
node_game -->|"uses"| node_audio
node_menu -->|"opens"| node_stage_select
node_menu -->|"opens"| node_library
node_menu -->|"uses"| node_settings
node_menu -->|"controls"| node_audio
node_input -->|"controls"| node_ingame_ui
node_input -->|"controls"| node_camera
node_input -->|"edits"| node_stage_builder
node_stage_select -.->|"selects"| node_stage_content
node_stage_builder -->|"updates"| node_node_family
node_stage_builder -->|"manages"| node_connection
node_stage_builder -->|"tracks"| node_user
node_node_family -->|"processes"| node_user
node_node_family -->|"presents"| node_question
node_node_family -->|"delegates"| node_node_support
node_connection -->|"transports"| node_user
node_ingame_ui -->|"reads"| node_stage_builder
node_ingame_ui -->|"controls"| node_node_family
node_library -->|"documents"| node_node_family
node_library -->|"documents"| node_connection
node_tutorial -->|"guides"| node_stage_builder
node_tutorial -.->|"uses"| node_cutscene
node_stage_content -->|"extends"| node_stage_builder
node_stage_builder -->|"uses"| node_save
node_question -.->|"loads"| node_question_bank
node_game -->|"creates"| node_stage_content

click node_launcher "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/Main.java"
click node_game "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/game/Game.java"
click node_settings "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/game/GameSettings.java"
click node_save "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/game/SaveData.java"
click node_audio "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/game/AudioManager.java"
click node_menu "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/control/MainMenuUI.java"
click node_stage_select "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/control/StageSelectUI.java"
click node_library "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/control/LibraryUI.java"
click node_ingame_ui "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/control/InGameUI.java"
click node_input "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/control/InputHandler.java"
click node_camera "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/control/CamControls.java"
click node_pause "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/control/StagePauseController.java"
click node_results "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/control/StageResultController.java"
click node_stage_builder "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/builders/GameStage.java"
click node_node_family "https://github.com/qlychn/an-error-caused-a-bottleneck-/tree/main/src/scripts/game/gameObjects/Node"
click node_connection "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/game/gameObjects/Connection.java"
click node_user "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/game/gameObjects/User.java"
click node_question "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/game/gameObjects/Question.java"
click node_node_support "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/game/gameObjects/Node/NodeSupport.java"
click node_cutscene "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/builders/cutsceneBuilder.java"
click node_tutorial "https://github.com/qlychn/an-error-caused-a-bottleneck-/blob/main/src/scripts/stages/TutorialStage.java"
click node_stage_content "https://github.com/qlychn/an-error-caused-a-bottleneck-/tree/main/src/scripts/stages"
click node_question_bank "https://github.com/qlychn/an-error-caused-a-bottleneck-/tree/main/src/scripts/builders/questions"

classDef toneNeutral fill:#f8fafc,stroke:#334155,stroke-width:1.5px,color:#0f172a
classDef toneBlue fill:#dbeafe,stroke:#2563eb,stroke-width:1.5px,color:#172554
classDef toneAmber fill:#fef3c7,stroke:#d97706,stroke-width:1.5px,color:#78350f
classDef toneMint fill:#dcfce7,stroke:#16a34a,stroke-width:1.5px,color:#14532d
classDef toneRose fill:#ffe4e6,stroke:#e11d48,stroke-width:1.5px,color:#881337
classDef toneIndigo fill:#e0e7ff,stroke:#4f46e5,stroke-width:1.5px,color:#312e81
classDef toneTeal fill:#ccfbf1,stroke:#0f766e,stroke-width:1.5px,color:#134e4a
class node_launcher,node_game,node_settings,node_save,node_audio toneBlue
class node_menu,node_stage_select,node_library,node_ingame_ui,node_input,node_camera,node_pause,node_results toneAmber
class node_stage_builder,node_node_family,node_connection,node_user,node_question,node_node_support toneMint
class node_cutscene,node_tutorial,node_stage_content,node_question_bank toneRose
class node_player toneIndigo
```


## 🗃️ ⌇ Project Structure

```
📁 An-Error-Caused-a-Bottleneck-/
├── 📁 .vscode/                     (VS Code launch & workspace settings)
├── 📁 docs/
│   ├── 📁 readme/                  
│   ├── 📁 team/                    
│   └── 📄 PROJECT PROPOSAL.pdf
├── 📁 screenshots/
│   ├── 📁 Updates/                 
├── 📁 src/
│   ├── 📁 assets/
│   │   ├── 📁 skin/                (UI atlases, JSON skins, fonts)
│   │   └── 📁 stages/              (stage state icons)
│   │   
placeholderNode.png, questionBox.png, etc.)
│   ├── 📁 scripts/
│   │   ├── 📁 builders/
│   │   │   ├── 📁 questions/       
│   │   │   ├── ☕ CutsceneBuilder.java
│   │   │   └── ☕ GameStage.java
│   │   ├── 📁 control/             (CamControls, InputHandler, & UI screens)
│   │   ├── 📁 game/
│   │   │   ├── 📁 gameObjects/     (Node, User, Question, Background, NodeSupport, etc.)
│   │   │   ├── ☕ Game.java
│   │   │   └── ☕ GameSettings.java
│   │   └── 📁 stages/              (testStage1.java)
│   └── ☕ Main.java
├── 📁 target/                      (build output, generated by Maven)
├── 📄 .gitattributes
├── 📄 .gitignore
├── 📄 pom.xml
└── 📄 README.md

📁 docs/ — project proposal, team icons, and README graphics
📁 screenshots/ — UI mockups and weekly development documentation 
📁 src/assets/ — UI skins, fonts, stage icons, and game sprites
📁 src/scripts/ — modular Java packages (builders, control, game, stages) and JSON question definitions
📄 pom.xml — Maven config (Java 17, libGDX 1.12.1, `org.json`)
```

## (づ•ᴗ•)づ ᯓ ⌇ L O A F E R Z Z

<table align="center">
  <tr>
    <td align="center" width="33%"><img src="src/assets/gitassets/member1.png" alt="[Full Name]" height="300"></td>
    <td align="center" width="33%"><img src="src/assets/gitassets/member2.png" alt="[Full Name]" height="300"></td>
    <td align="center" width="33%"><img src="src/assets/gitassets/member3.png" alt="[Full Name]" height="300"></td>
  </tr>
  <tr>
    <td align="center" width="33%"><b>[Qlychn]</b><br>[Project Leader &amp; Lead Programmer]<br><br><a href="https://github.com/Qlychn"><img src="https://img.shields.io/badge/GITHUB-Qlychn-0d5706?style=for-the-badge&amp;logo=github&amp;logoColor=white&labelColor=5e1287" alt="GitHub: Qlychn"></a></td>
    <td align="center" width="33%"><b>[Frog / Enokii]</b><br>[Programmer]<br><br><a href="https://github.com/Haru-Mb"><img src="https://img.shields.io/badge/GITHUB-Harukii-0d5706?style=for-the-badge&logo=github&logoColor=white&labelColor=5e1287" alt="GitHub: Harukii"></a></td>
    <td align="center" width="33%"><b>[Alcor / Hoe]</b><br>[Programmer]<br><br><a href="https://github.com/Planetary-hub"><img src="https://img.shields.io/badge/GITHUB-Alcor-0d5706?style=for-the-badge&amp;logo=github&amp;logoColor=white&labelColor=5e1287" alt="GitHub: Alcor"></a></td>
  </tr>
</table>

## ✎ ༘⋆ ⌇ Acknowledgments

The team would like to thank our instructor **Ms. Fatima Marie Agdon** for the guidance and for helping us understand and apply the concepts used in this project 〜⁠(⁠꒪⁠꒳⁠꒪⁠)⁠〜. Give her a follow on (｡•̀ᴗ-)✧ .

<div align="center">
  <a href="https://github.com/morepancakestacks">
    <img src="https://img.shields.io/badge/GITHUB-marie ♡-F88379?style=for-the-badge&logo=github&logoColor=white&labelColor=F88379" alt="GitHub: marie ♡">
  </a>
</div>

Special Thanks to:

- ╰┈➤ [libGDX](https://libgdx.com/) for the game framework and its [Maven integration guide](https://libgdx.com/wiki/articles/maven-integration)
- ╰┈➤ [org.json (JSON in Java)](https://mvnrepository.com/artifact/org.json/json) for JSON handling
- ╰┈➤ [Pravin's beginner's guide to `pom.xml` and Maven](https://medium.com/@pravinmuruganantham123/a-beginners-guide-to-pom-xml-and-maven-0c2680bc347d) for the `pom.xml` template

## ᥫ᭡ ⌇ Thank You!

Thank you for taking the time to check out **An Error Caused a Bottleneck**! If you liked it, please leave a ⭐ on the repo.

[![Thank you](src/assets/gitassets/thankyou.svg)](src/assets/gitassets/thankyou.svg)

---

*Made with ☕, 💻, and a lot of scolding of a lazy frog by **L O A F | code***
