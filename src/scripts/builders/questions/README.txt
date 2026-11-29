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
acceptRateChange (optional) shown in the header, -0.30 shows as "User accept rate -30%"
reward           (optional) added to the node's userAcceptRate when solved, 0.15 = +15%
maxWrong         (optional) the question FAILS once this many wrong solutions have been picked (whole number >= 1). Leave out for unlimited
code             (required) list of strings, one per code line (lines are numbered automatically)
solutions        (required) 2 or more. Each one has:
    text      the button / list label (keep it short)
    correct   true or false. The question is solved when ALL correct ones are picked
    lines     optional [first, last] code line numbers (1-based) that light up when it is picked

JSON REMINDERS: use double quotes, no comma after the last item, a quote inside text is \"
