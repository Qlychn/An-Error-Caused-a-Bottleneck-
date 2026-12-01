QUESTIONS FOLDER
================
Every .json file in this folder is ONE question for Node.startQuestion().
 - Add a question : drop a new .json file in here (copy _template.json).
 - Delete one     : delete its file.
 - Disable one    : rename it so it starts with "_" (like _template.json) or change .json to .txt
No code changes or recompiling needed. The folder is re-read every time a question starts,
so you can even edit files while the game is running.
A file with a typo is skipped and the reason is printed in the console (the game keeps running).

FIELDS
------
problem          (required) text under "User accept rate ..." in the header
acceptRateChange (optional) the ERROR: efficiency changes by this when the question starts (-0.30 = -30%). Also shown in the header
reward           (optional) BASE efficiency gained when solved (0.38 = +38%). Gets bigger when the node's efficiency is low (comeback). Keep it above |acceptRateChange|
maxWrong         (optional) the question FAILS once this many wrong solutions were picked (whole number >= 1). Leave out = it can never fail
code             (required) list of strings, one per code line (lines are numbered automatically)
solutions        (required) 2 or more. Each one has:
    text      the button / list label (keep it short)
    correct   true or false. The question is solved when ALL correct ones are picked
    lines     optional [first, last] code line numbers (1-based) that light up when it is picked

JSON REMINDERS: use double quotes, no comma after the last item, a quote inside text is \"

EFFICIENCY RULES (set in Node / NodeSupport)
--------------------------------------------
 - every node starts at efficiency 1 (limits: 0.1 to 2)
 - question starts : efficiency += acceptRateChange              (the error hits)
 - solved          : efficiency += reward * (1 + (1 - efficiency))  when efficiency < 1, so a weak node recovers faster
 - failed          : efficiency -= |acceptRateChange| * 0.5 * (share of correct answers missed)
 - reward is always bigger than |acceptRateChange| so solving more than repairs the error
 - the numbers (0.1, 2, 0.5, comeback bonus) are constants at the top of NodeSupport.java
