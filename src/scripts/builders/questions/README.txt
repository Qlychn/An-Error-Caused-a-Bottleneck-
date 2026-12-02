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
reward           (optional) efficiency gained for EACH correct answer picked (0.07 = +7% per correct, so 2 correct = +14%). The reward must ALWAYS be at least |acceptRateChange| (aim for +1%: error -9% -> reward 9-10%). Keep 2 x reward at 30% or less
code             (required) list of strings, one per code line (lines are numbered automatically)
solutions        (required) 2 or more. Each one has:
    text      the button / list label (keep it short)
    correct   true or false. The player only gets 2 picks per question
    lines     optional [first, last] code line numbers (1-based) that light up when it is picked

JSON REMINDERS: use double quotes, no comma after the last item, a quote inside text is \"

EFFICIENCY RULES (set in Node / NodeSupport)
--------------------------------------------
 - every node starts at efficiency 1 (limits: 0.1 to 2)
 - question starts : efficiency += acceptRateChange              (the error hits)
 - the player gets only 2 picks (right or wrong); the question ends after the 2nd pick
 - every correct pick : efficiency += reward                      (2 correct = double reward)
 - 1 correct + 1 wrong: just the one reward, no penalty
 - redemption         : if efficiency is below 1.00 the reward gets +10% (up to +15% at efficiency 0.5 or lower)
 - both wrong         : efficiency -= (|acceptRateChange| * mult) / 2
                        mult = 1.2 + 0.01 for every 1% the node's efficiency is below 100%
 - the numbers (0.1, 2, 1.2) are constants at the top of NodeSupport.java
