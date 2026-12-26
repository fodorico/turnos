"""CSV files for the business to open in Excel or Google Sheets, and to bring customers in."""

import csv
import io
import unicodedata
from collections.abc import Iterable, Sequence

from fastapi import Response

# A cell starting with one of these runs as a formula in a spreadsheet.
_FORMULA = ("=", "+", "-", "@", "\t", "\r")


def _cell(value: object) -> str:
    text = "" if value is None else str(value)
    return "'" + text if text.startswith(_FORMULA) else text


def csv_response(
    filename: str, header: Sequence[str], rows: Iterable[Sequence[object]]
) -> Response:
    """A CSV download. It starts with a byte order mark so Excel reads the accents right, and no
    cell can run as a formula."""
    out = io.StringIO()
    writer = csv.writer(out)
    writer.writerow(header)
    for row in rows:
        writer.writerow([_cell(value) for value in row])
    return Response(
        content="\ufeff" + out.getvalue(),
        media_type="text/csv; charset=utf-8",
        headers={"Content-Disposition": f'attachment; filename="{filename}"'},
    )


def _key(name: str) -> str:
    plain = unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode()
    return plain.strip().lower().replace(" ", "_")


# The columns an import understands, by the names people give them.
COLUMNS = {
    "nombre": "full_name",
    "name": "full_name",
    "full_name": "full_name",
    "nombre_y_apellido": "full_name",
    "telefono": "phone",
    "phone": "phone",
    "celular": "phone",
    "whatsapp": "phone",
    "email": "email",
    "mail": "email",
    "correo": "email",
    "etiquetas": "tags",
    "tags": "tags",
    "notas": "notes",
    "notes": "notes",
}


def read_rows(text: str, limit: int) -> tuple[list[tuple[int, dict[str, str]]], set[str]]:
    """The rows of a CSV with a header, as {field: value} by the line they're on, and the fields
    found. Commas, semicolons or tabs separate the columns."""
    text = text.lstrip("\ufeff")
    first = text.splitlines()[0] if text else ""
    try:
        dialect: type[csv.Dialect] | csv.Dialect = csv.Sniffer().sniff(first, delimiters=",;\t")
    except csv.Error:
        dialect = csv.excel
    reader = csv.reader(io.StringIO(text), dialect)
    header = next(reader, [])
    fields = [COLUMNS.get(_key(name)) for name in header]
    rows = []
    for index, values in enumerate(reader, start=2):
        if index - 1 > limit:
            break
        if not any(value.strip() for value in values):
            continue
        rows.append(
            (
                index,
                {
                    field: value.strip()
                    for field, value in zip(fields, values, strict=False)
                    if field is not None
                },
            )
        )
    return rows, {field for field in fields if field is not None}
