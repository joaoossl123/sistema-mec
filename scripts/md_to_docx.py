"""Converte DOCUMENTACAO.md para Word (.docx) com formatação."""
import re
import sys
from pathlib import Path

from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor
from docx.oxml import OxmlElement


def set_cell_shading(cell, color_hex: str):
    shading = OxmlElement("w:shd")
    shading.set(qn("w:fill"), color_hex)
    shading.set(qn("w:val"), "clear")
    cell._tc.get_or_add_tcPr().append(shading)


def add_formatted_run(paragraph, text: str):
    """Adiciona texto com **negrito** e `código inline`."""
    pattern = re.compile(r"(\*\*[^*]+\*\*|`[^`]+`)")
    pos = 0
    for match in pattern.finditer(text):
        if match.start() > pos:
            paragraph.add_run(text[pos : match.start()])
        chunk = match.group()
        if chunk.startswith("**"):
            run = paragraph.add_run(chunk[2:-2])
            run.bold = True
        else:
            run = paragraph.add_run(chunk[1:-1])
            run.font.name = "Consolas"
            run.font.size = Pt(9)
            run.font.color.rgb = RGBColor(0xC7, 0x25, 0x4E)
        pos = match.end()
    if pos < len(text):
        paragraph.add_run(text[pos:])


def parse_table_row(line: str) -> list[str]:
    cells = [c.strip() for c in line.strip().strip("|").split("|")]
    return cells


def is_table_separator(line: str) -> bool:
    return bool(re.match(r"^\|[\s\-:|]+\|$", line.strip()))


def convert_md_to_docx(md_path: Path, docx_path: Path):
    lines = md_path.read_text(encoding="utf-8").splitlines()
    doc = Document()

    # Margens e estilo base
    for section in doc.sections:
        section.top_margin = Cm(2)
        section.bottom_margin = Cm(2)
        section.left_margin = Cm(2.5)
        section.right_margin = Cm(2.5)

    style = doc.styles["Normal"]
    style.font.name = "Calibri"
    style.font.size = Pt(11)

    i = 0
    in_code = False
    code_lines: list[str] = []
    code_lang = ""

    while i < len(lines):
        line = lines[i]

        # Bloco de código
        if line.strip().startswith("```"):
            if not in_code:
                in_code = True
                code_lang = line.strip().removeprefix("```").strip()
                code_lines = []
            else:
                in_code = False
                p = doc.add_paragraph()
                p.paragraph_format.left_indent = Cm(0.5)
                p.paragraph_format.space_before = Pt(6)
                p.paragraph_format.space_after = Pt(6)
                run = p.add_run("\n".join(code_lines))
                run.font.name = "Consolas"
                run.font.size = Pt(9)
                run.font.color.rgb = RGBColor(0x1E, 0x1E, 0x1E)
                # Fundo cinza via shading no parágrafo
                pPr = p._p.get_or_add_pPr()
                shd = OxmlElement("w:shd")
                shd.set(qn("w:fill"), "F5F5F5")
                shd.set(qn("w:val"), "clear")
                pPr.append(shd)
                if code_lang:
                    cap = doc.add_paragraph(f"Linguagem: {code_lang}")
                    cap.runs[0].font.size = Pt(8)
                    cap.runs[0].font.italic = True
                    cap.runs[0].font.color.rgb = RGBColor(0x66, 0x66, 0x66)
            i += 1
            continue

        if in_code:
            code_lines.append(line)
            i += 1
            continue

        stripped = line.strip()

        # Linha em branco
        if not stripped:
            i += 1
            continue

        # Separador
        if stripped == "---":
            doc.add_paragraph("_" * 60).runs[0].font.color.rgb = RGBColor(0xCC, 0xCC, 0xCC)
            i += 1
            continue

        # Título H1
        if stripped.startswith("# ") and not stripped.startswith("## "):
            p = doc.add_heading(stripped[2:].strip(), level=0)
            p.alignment = WD_ALIGN_PARAGRAPH.CENTER
            i += 1
            continue

        # Título H2
        if stripped.startswith("## "):
            doc.add_heading(stripped[3:].strip(), level=1)
            i += 1
            continue

        # Título H3
        if stripped.startswith("### "):
            doc.add_heading(stripped[4:].strip(), level=2)
            i += 1
            continue

        # Blockquote
        if stripped.startswith("> "):
            p = doc.add_paragraph()
            p.paragraph_format.left_indent = Cm(1)
            add_formatted_run(p, stripped[2:])
            for run in p.runs:
                run.font.italic = True
                run.font.color.rgb = RGBColor(0x44, 0x44, 0x44)
            i += 1
            continue

        # Tabela
        if stripped.startswith("|") and i + 1 < len(lines) and is_table_separator(lines[i + 1]):
            headers = parse_table_row(stripped)
            i += 2  # pula header e separator
            rows = []
            while i < len(lines) and lines[i].strip().startswith("|"):
                rows.append(parse_table_row(lines[i]))
                i += 1
            table = doc.add_table(rows=1 + len(rows), cols=len(headers))
            table.style = "Table Grid"
            for col, h in enumerate(headers):
                cell = table.rows[0].cells[col]
                cell.text = ""
                p = cell.paragraphs[0]
                run = p.add_run(re.sub(r"\*\*([^*]+)\*\*", r"\1", h))
                run.bold = True
                run.font.size = Pt(10)
                set_cell_shading(cell, "1565C0")
                run.font.color.rgb = RGBColor(0xFF, 0xFF, 0xFF)
            for r_idx, row in enumerate(rows):
                for c_idx, val in enumerate(row):
                    if c_idx < len(headers):
                        cell = table.rows[r_idx + 1].cells[c_idx]
                        cell.text = ""
                        p = cell.paragraphs[0]
                        add_formatted_run(p, val)
                        for run in p.runs:
                            run.font.size = Pt(10)
            doc.add_paragraph()
            continue

        # Lista com bullet
        if stripped.startswith("- "):
            p = doc.add_paragraph(style="List Bullet")
            add_formatted_run(p, stripped[2:])
            i += 1
            continue

        # Parágrafo normal
        p = doc.add_paragraph()
        add_formatted_run(p, stripped)
        i += 1

    doc.save(str(docx_path))
    print(f"Documento gerado: {docx_path}")


if __name__ == "__main__":
    root = Path(__file__).resolve().parent.parent
    md = root / "DOCUMENTACAO.md"
    out = root / "DOCUMENTACAO.docx"
    if not md.exists():
        print(f"Arquivo não encontrado: {md}", file=sys.stderr)
        sys.exit(1)
    convert_md_to_docx(md, out)
