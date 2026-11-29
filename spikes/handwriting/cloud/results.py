"""What a provider returns for one page: a reading, or the reason there is none."""

from dataclasses import dataclass


@dataclass(frozen=True)
class Reading:
    text: str
    seconds: float
    input_tokens: int
    output_tokens: int  # billed output, thinking included
    thinking_tokens: int
    usd: float  # at the paid list price, whatever was actually billed
    finish: str
    served_model: str


@dataclass(frozen=True)
class Failure:
    message: str
    ends_run: bool = False  # no further page of this run can succeed now


def list_price(prices, model, input_tokens, output_tokens):
    """USD for one request, from a table of model -> (input, output) prices per million tokens."""
    input_price, output_price = prices[model]
    return (input_tokens * input_price + output_tokens * output_price) / 1e6
