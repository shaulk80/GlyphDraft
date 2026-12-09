"""One text translated with the prompt under test: the marked form by default ("plain" with PROMPT_VARIANT=plain)."""

import claude
import prompt


def translate(model, effort, source, target, text, max_tokens=16000):
    """(translation, answer, problem): problem is "" or what is wrong (markers missing, repeated or out of order)."""
    if prompt.VARIANT == "plain":
        answer = claude.ask(model, effort, prompt.system(source, target), prompt.user(source, target, text), max_tokens)
        return prompt.clean(answer.text), answer, ""

    marked, count = prompt.mark(text)
    answer = claude.ask(model, effort, prompt.system_numbered(source, target), prompt.user(source, target, marked), max_tokens)
    lines = prompt.unmark(prompt.clean(answer.text), count)
    if lines is None:
        return "", answer, "markers wrong"

    return prompt.rebuild(text, lines), answer, ""
