from __future__ import annotations

import html
import math
import os
import re
import textwrap
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont
from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_LEFT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import cm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import (
    Flowable,
    HRFlowable,
    KeepTogether,
    ListFlowable,
    ListItem,
    PageBreak,
    Paragraph,
    Preformatted,
    SimpleDocTemplate,
    Spacer,
    Table,
    TableStyle,
    Image as RLImage,
)


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "docs" / "apostila-token-device-demo.md"
OUTPUT = ROOT / "docs" / "apostila-token-device-demo.pdf"
ASSETS_DIR = ROOT / "docs" / "assets"
DIAGRAM = ASSETS_DIR / "diagrama-fluxo-codigo.png"

PAGE_WIDTH, PAGE_HEIGHT = A4
GREEN = colors.HexColor("#1f7a5b")
GREEN_DARK = colors.HexColor("#13533e")
INK = colors.HexColor("#17211d")
MUTED = colors.HexColor("#66736c")
SOFT = colors.HexColor("#eef3ef")
LINE = colors.HexColor("#dbe3de")
WARN = colors.HexColor("#b25728")
CODE_BG = colors.HexColor("#edf2ef")


def register_fonts() -> tuple[str, str, str]:
    candidates = {
        "body": [
            r"C:\Windows\Fonts\arial.ttf",
            r"C:\Windows\Fonts\segoeui.ttf",
        ],
        "bold": [
            r"C:\Windows\Fonts\arialbd.ttf",
            r"C:\Windows\Fonts\segoeuib.ttf",
        ],
        "code": [
            r"C:\Windows\Fonts\consola.ttf",
            r"C:\Windows\Fonts\cour.ttf",
        ],
    }
    names = {"body": "Helvetica", "bold": "Helvetica-Bold", "code": "Courier"}
    for key, paths in candidates.items():
        for value in paths:
            path = Path(value)
            if path.exists():
                font_name = f"TokenDemo-{key}"
                pdfmetrics.registerFont(TTFont(font_name, str(path)))
                names[key] = font_name
                break
    return names["body"], names["bold"], names["code"]


BODY_FONT, BOLD_FONT, CODE_FONT = register_fonts()


def pil_font(size: int, bold: bool = False):
    candidates = [
        r"C:\Windows\Fonts\arialbd.ttf" if bold else r"C:\Windows\Fonts\arial.ttf",
        r"C:\Windows\Fonts\segoeuib.ttf" if bold else r"C:\Windows\Fonts\segoeui.ttf",
    ]
    for candidate in candidates:
        path = Path(candidate)
        if path.exists():
            return ImageFont.truetype(str(path), size=size)
    return ImageFont.load_default()


def draw_wrapped_text(draw: ImageDraw.ImageDraw, xy, text: str, font, fill, max_width: int, line_gap: int = 5):
    x, y = xy
    words = text.split()
    lines: list[str] = []
    current = ""
    for word in words:
        test = word if not current else f"{current} {word}"
        if draw.textbbox((0, 0), test, font=font)[2] <= max_width:
            current = test
        else:
            if current:
                lines.append(current)
            current = word
    if current:
        lines.append(current)

    for line in lines:
        draw.text((x, y), line, font=font, fill=fill)
        y += font.size + line_gap
    return y


def draw_box(draw: ImageDraw.ImageDraw, box, title: str, body: str, fill, outline=(219, 227, 222)):
    x1, y1, x2, y2 = box
    draw.rounded_rectangle(box, radius=22, fill=fill, outline=outline, width=3)
    draw.text((x1 + 26, y1 + 20), title, font=pil_font(30, True), fill=(23, 33, 29))
    draw_wrapped_text(draw, (x1 + 26, y1 + 66), body, pil_font(23), fill=(76, 93, 84), max_width=(x2 - x1 - 52))


def arrow(draw: ImageDraw.ImageDraw, start, end, label: str = "", color=(31, 122, 91)):
    draw.line([start, end], fill=color, width=5)
    x1, y1 = start
    x2, y2 = end
    angle = math.atan2(y2 - y1, x2 - x1)
    size = 16
    left = (
        x2 - size * math.cos(angle - 0.55),
        y2 - size * math.sin(angle - 0.55),
    )
    right = (
        x2 - size * math.cos(angle + 0.55),
        y2 - size * math.sin(angle + 0.55),
    )
    draw.polygon([end, left, right], fill=color)
    if label:
        lx = (x1 + x2) / 2
        ly = (y1 + y2) / 2
        font = pil_font(20, True)
        bbox = draw.textbbox((0, 0), label, font=font)
        pad = 9
        rect = (lx - (bbox[2] - bbox[0]) / 2 - pad, ly - 18, lx + (bbox[2] - bbox[0]) / 2 + pad, ly + 18)
        draw.rounded_rectangle(rect, radius=9, fill=(255, 255, 255), outline=(219, 227, 222), width=2)
        draw.text((rect[0] + pad, rect[1] + 4), label, font=font, fill=color)


def generate_diagram():
    ASSETS_DIR.mkdir(parents=True, exist_ok=True)
    width, height = 1900, 1320
    img = Image.new("RGB", (width, height), (245, 247, 244))
    draw = ImageDraw.Draw(img)

    draw.rectangle((0, 0, width, 150), fill=(31, 122, 91))
    draw.text((70, 38), "Diagrama do fluxo no código", font=pil_font(48, True), fill=(255, 255, 255))
    draw.text(
        (70, 96),
        "TOTP comprova posse do dispositivo; JWT sustenta as rotas protegidas.",
        font=pil_font(25),
        fill=(230, 243, 236),
    )

    boxes = {
        "browser": (70, 250, 420, 430),
        "device": (560, 210, 930, 390),
        "base32": (1050, 210, 1420, 390),
        "repo1": (1520, 210, 1820, 390),
        "app": (1050, 500, 1420, 680),
        "auth": (560, 770, 930, 950),
        "totp": (1050, 770, 1420, 950),
        "jwt": (1520, 770, 1820, 950),
        "filter": (560, 1080, 930, 1260),
        "routes": (1050, 1080, 1420, 1260),
        "repo2": (1520, 1080, 1820, 1260),
    }

    blue = (233, 237, 246)
    green_soft = (227, 242, 234)
    amber = (247, 233, 223)
    white = (255, 255, 255)

    draw_box(draw, boxes["browser"], "Navegador / app.js", "Chama endpoints, mostra QR Code, guarda JWT em memória e envia Bearer token.", white)
    draw_box(draw, boxes["device"], "DeviceController + Service", "Recebe /enroll, valida usuário fixo e registra o dispositivo.", green_soft)
    draw_box(draw, boxes["base32"], "Base32 + QR Code", "Gera segredo, monta otpauth URI e transforma em PNG base64.", green_soft)
    draw_box(draw, boxes["repo1"], "DeviceRepository", "ConcurrentHashMap com deviceId, secret, revoked e lastUsedTimeStep.", blue)
    draw_box(draw, boxes["app"], "App autenticador TOTP", "Escaneia QR Code e gera códigos de 6 dígitos a cada 30s.", amber)
    draw_box(draw, boxes["auth"], "AuthController + Service", "Recebe /verify-totp, rejeita revogado/reuso e coordena login.", green_soft)
    draw_box(draw, boxes["totp"], "TotpService", "Recalcula HOTP(secret, timeStep) com HMAC-SHA1 e tolerância ±1.", green_soft)
    draw_box(draw, boxes["jwt"], "JwtService", "Assina JWT HS256 com sub, device_id, amr, iat, exp e iss.", blue)
    draw_box(draw, boxes["filter"], "JwtAuthenticationFilter", "Lê Authorization Bearer, valida JWT e popula SecurityContextHolder.", blue)
    draw_box(draw, boxes["routes"], "Rotas protegidas", "/api/me, /api/devices e /api/devices/{id}/revoke.", white)
    draw_box(draw, boxes["repo2"], "DeviceRepository", "Lista dispositivos e marca revoked=true na revogação.", blue)

    # Enrollment path
    arrow(draw, (420, 310), (560, 300), "1 POST /enroll")
    arrow(draw, (930, 300), (1050, 300), "2 segredo + QR")
    arrow(draw, (1420, 300), (1520, 300), "3 salva")
    arrow(draw, (1235, 390), (1235, 500), "4 QR")
    arrow(draw, (1050, 600), (420, 385), "5 código TOTP", color=(178, 87, 40))

    # Login/JWT path
    arrow(draw, (420, 390), (560, 850), "6 verify-totp")
    arrow(draw, (930, 850), (1050, 850), "7 valida")
    arrow(draw, (1420, 850), (1520, 850), "8 emite JWT")
    arrow(draw, (1520, 900), (420, 410), "9 JWT", color=(53, 75, 125))

    # Protected path
    arrow(draw, (420, 420), (560, 1170), "10 Bearer")
    arrow(draw, (930, 1170), (1050, 1170), "11 libera")
    arrow(draw, (1420, 1170), (1520, 1170), "12 lista/revoga")

    draw.text((70, 1228), "Leitura rápida: primeiro nasce o segredo TOTP; depois o TOTP autentica; por fim o JWT protege as próximas requisições.", font=pil_font(25, True), fill=(19, 83, 62))
    img.save(DIAGRAM)
    return DIAGRAM


class ChapterTitle(Flowable):
    def __init__(self, text: str, number: int | None = None):
        super().__init__()
        self.text = text
        self.number = number
        self.width = 0
        self.height = 2.15 * cm

    def wrap(self, availWidth, availHeight):
        self.width = availWidth
        return self.width, self.height

    def draw(self):
        c = self.canv
        c.saveState()
        c.setFillColor(SOFT)
        c.roundRect(0, 0.25 * cm, self.width, 1.65 * cm, 8, fill=1, stroke=0)
        c.setFillColor(GREEN)
        c.roundRect(0, 0.25 * cm, 0.26 * cm, 1.65 * cm, 4, fill=1, stroke=0)
        if self.number is not None:
            c.setFillColor(GREEN_DARK)
            c.setFont(BOLD_FONT, 9)
            c.drawString(0.55 * cm, 1.42 * cm, f"CAPÍTULO {self.number:02d}")
        c.setFillColor(INK)
        c.setFont(BOLD_FONT, 18)
        c.drawString(0.55 * cm, 0.73 * cm, self.text[:95])
        c.restoreState()


class Callout(Flowable):
    palette = {
        "Conceito-chave": (GREEN, SOFT),
        "No código": (colors.HexColor("#354b7d"), colors.HexColor("#e9edf6")),
        "Atenção": (WARN, colors.HexColor("#f7e9df")),
        "Resposta curta para apresentação": (GREEN_DARK, colors.HexColor("#e3f2ea")),
    }

    def __init__(self, label: str, text: str, style: ParagraphStyle):
        super().__init__()
        self.label = label
        self.text = text
        self.style = style
        self.width = 0
        self.height = 0
        self._paragraph: Paragraph | None = None

    def wrap(self, availWidth, availHeight):
        border, bg = self.palette.get(self.label, (GREEN, SOFT))
        del border, bg
        content = f"<b>{html.escape(self.label)}:</b> {inline_markup(self.text)}"
        self._paragraph = Paragraph(content, self.style)
        _, h = self._paragraph.wrap(availWidth - 0.9 * cm, availHeight)
        self.width = availWidth
        self.height = h + 0.58 * cm
        return self.width, self.height

    def draw(self):
        border, bg = self.palette.get(self.label, (GREEN, SOFT))
        c = self.canv
        c.saveState()
        c.setFillColor(bg)
        c.roundRect(0, 0, self.width, self.height, 6, fill=1, stroke=0)
        c.setFillColor(border)
        c.roundRect(0, 0, 0.16 * cm, self.height, 3, fill=1, stroke=0)
        if self._paragraph:
            self._paragraph.drawOn(c, 0.45 * cm, 0.25 * cm)
        c.restoreState()


def inline_markup(text: str) -> str:
    escaped = html.escape(text)
    escaped = re.sub(r"`([^`]+)`", rf'<font name="{CODE_FONT}" backColor="#edf2ef">\1</font>', escaped)
    escaped = re.sub(r"\*\*([^*]+)\*\*", rf"<b>\1</b>", escaped)
    return escaped


def make_styles():
    base = getSampleStyleSheet()
    styles = {}
    styles["Body"] = ParagraphStyle(
        "TokenBody",
        parent=base["BodyText"],
        fontName=BODY_FONT,
        fontSize=10.2,
        leading=14.6,
        textColor=INK,
        spaceAfter=7,
    )
    styles["BodySmall"] = ParagraphStyle(
        "TokenBodySmall",
        parent=styles["Body"],
        fontSize=8.6,
        leading=11.5,
        textColor=MUTED,
    )
    styles["H1"] = ParagraphStyle(
        "TokenH1",
        parent=styles["Body"],
        fontName=BOLD_FONT,
        fontSize=21,
        leading=25,
        textColor=INK,
        spaceBefore=8,
        spaceAfter=10,
    )
    styles["H2"] = ParagraphStyle(
        "TokenH2",
        parent=styles["Body"],
        fontName=BOLD_FONT,
        fontSize=15,
        leading=19,
        textColor=GREEN_DARK,
        spaceBefore=12,
        spaceAfter=7,
    )
    styles["H3"] = ParagraphStyle(
        "TokenH3",
        parent=styles["Body"],
        fontName=BOLD_FONT,
        fontSize=12,
        leading=15,
        textColor=INK,
        spaceBefore=9,
        spaceAfter=5,
    )
    styles["CoverTitle"] = ParagraphStyle(
        "TokenCoverTitle",
        parent=styles["Body"],
        fontName=BOLD_FONT,
        fontSize=34,
        leading=39,
        textColor=INK,
        alignment=TA_CENTER,
        spaceAfter=18,
    )
    styles["CoverSubtitle"] = ParagraphStyle(
        "TokenCoverSubtitle",
        parent=styles["Body"],
        fontSize=14,
        leading=19,
        textColor=MUTED,
        alignment=TA_CENTER,
        spaceAfter=26,
    )
    styles["Code"] = ParagraphStyle(
        "TokenCode",
        fontName=CODE_FONT,
        fontSize=7.8,
        leading=10,
        textColor=colors.HexColor("#101614"),
        backColor=CODE_BG,
        borderColor=LINE,
        borderWidth=0.5,
        borderPadding=7,
        spaceAfter=10,
    )
    styles["TOC"] = ParagraphStyle(
        "TokenTOC",
        parent=styles["Body"],
        leftIndent=0.2 * cm,
        firstLineIndent=-0.2 * cm,
        spaceAfter=5,
    )
    styles["Callout"] = ParagraphStyle(
        "TokenCallout",
        parent=styles["Body"],
        fontSize=9.6,
        leading=13.5,
        spaceAfter=0,
    )
    return styles


STYLES = make_styles()


def wrap_code(text: str, width: int = 92) -> str:
    lines: list[str] = []
    for line in text.splitlines():
        if len(line) <= width:
            lines.append(line)
        else:
            indent = len(line) - len(line.lstrip(" "))
            wrapped = textwrap.wrap(
                line,
                width=width,
                subsequent_indent=" " * min(indent + 4, 18),
                replace_whitespace=False,
                drop_whitespace=False,
            )
            lines.extend(wrapped or [""])
    return "\n".join(lines)


def paragraph(text: str, style_name: str = "Body") -> Paragraph:
    return Paragraph(inline_markup(text), STYLES[style_name])


def table_from_rows(rows: list[list[str]]) -> Table:
    processed = []
    for row_index, row in enumerate(rows):
        style = STYLES["BodySmall"] if row_index else ParagraphStyle(
            "HeaderCell",
            parent=STYLES["BodySmall"],
            fontName=BOLD_FONT,
            textColor=colors.white,
        )
        processed.append([Paragraph(inline_markup(cell), style) for cell in row])

    col_count = max(len(row) for row in rows)
    if col_count == 2:
        widths = [4.6 * cm, 10.4 * cm]
    elif col_count == 3:
        widths = [3.5 * cm, 5.4 * cm, 6.1 * cm]
    else:
        widths = [15.4 * cm / col_count] * col_count

    table = Table(processed, colWidths=widths, hAlign="LEFT", repeatRows=1)
    table.setStyle(TableStyle([
        ("BACKGROUND", (0, 0), (-1, 0), GREEN_DARK),
        ("TEXTCOLOR", (0, 0), (-1, 0), colors.white),
        ("GRID", (0, 0), (-1, -1), 0.35, LINE),
        ("BACKGROUND", (0, 1), (-1, -1), colors.white),
        ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("LEFTPADDING", (0, 0), (-1, -1), 6),
        ("RIGHTPADDING", (0, 0), (-1, -1), 6),
        ("TOPPADDING", (0, 0), (-1, -1), 5),
        ("BOTTOMPADDING", (0, 0), (-1, -1), 5),
    ]))
    return table


def image_from_markdown(alt: str, image_path: str):
    path = (SOURCE.parent / image_path).resolve()
    with Image.open(path) as img:
        original_width, original_height = img.size

    target_width = 15.2 * cm
    target_height = target_width * original_height / original_width
    image = RLImage(str(path), width=target_width, height=target_height)
    caption_style = ParagraphStyle(
        "ImageCaption",
        parent=STYLES["BodySmall"],
        alignment=TA_CENTER,
        fontName=BODY_FONT,
        textColor=MUTED,
        spaceBefore=5,
        spaceAfter=12,
    )
    caption = Paragraph(inline_markup(f"Figura: {alt}"), caption_style)
    return KeepTogether([image, caption])


def parse_markdown(md: str):
    lines = md.splitlines()
    title = "Token Device Demo"
    subtitle = ""
    toc: list[str] = []
    flowables = []
    pending_paragraph: list[str] = []
    pending_bullets: list[str] = []
    pending_numbered: list[str] = []
    in_code = False
    code_lines: list[str] = []
    table_rows: list[list[str]] = []
    chapter_count = 0

    def flush_paragraph():
        nonlocal pending_paragraph
        if pending_paragraph:
            text = " ".join(part.strip() for part in pending_paragraph).strip()
            if text:
                flowables.append(paragraph(text))
            pending_paragraph = []

    def flush_bullets():
        nonlocal pending_bullets
        if pending_bullets:
            items = [ListItem(paragraph(item), leftIndent=12) for item in pending_bullets]
            flowables.append(ListFlowable(items, bulletType="bullet", leftIndent=16, bulletFontName=BOLD_FONT))
            flowables.append(Spacer(1, 4))
            pending_bullets = []

    def flush_numbered():
        nonlocal pending_numbered
        if pending_numbered:
            items = [ListItem(paragraph(item), leftIndent=12) for item in pending_numbered]
            flowables.append(ListFlowable(items, bulletType="1", leftIndent=18, bulletFontName=BOLD_FONT))
            flowables.append(Spacer(1, 4))
            pending_numbered = []

    def flush_table():
        nonlocal table_rows
        if table_rows:
            flowables.append(table_from_rows(table_rows))
            flowables.append(Spacer(1, 10))
            table_rows = []

    def flush_all():
        flush_paragraph()
        flush_bullets()
        flush_numbered()
        flush_table()

    for raw in lines:
        line = raw.rstrip()

        if line.startswith("```"):
            flush_all()
            if in_code:
                flowables.append(Preformatted(wrap_code("\n".join(code_lines)), STYLES["Code"]))
                code_lines = []
                in_code = False
            else:
                in_code = True
            continue

        if in_code:
            code_lines.append(line)
            continue

        if not line.strip():
            flush_all()
            continue

        if line.startswith("|") and line.endswith("|"):
            flush_paragraph()
            flush_bullets()
            flush_numbered()
            cells = [cell.strip() for cell in line.strip("|").split("|")]
            if all(set(cell) <= {"-", ":", " "} for cell in cells):
                continue
            table_rows.append(cells)
            continue
        else:
            flush_table()

        image_match = re.match(r"^!\[([^\]]*)\]\(([^)]+)\)$", line.strip())
        if image_match:
            flush_all()
            flowables.append(image_from_markdown(image_match.group(1), image_match.group(2)))
            continue

        if line.startswith("# "):
            flush_all()
            title = line[2:].strip()
            continue

        if line.startswith("## "):
            flush_all()
            text = line[3:].strip()
            if not subtitle:
                subtitle = text
                continue
            chapter_count += 1
            toc.append(text)
            if chapter_count > 1:
                flowables.append(Spacer(1, 8))
            flowables.append(ChapterTitle(text, chapter_count))
            continue

        if line.startswith("### "):
            flush_all()
            flowables.append(Paragraph(inline_markup(line[4:].strip()), STYLES["H2"]))
            continue

        if line.startswith("> "):
            flush_all()
            text = line[2:].strip()
            label = "Conceito-chave"
            if ":" in text:
                possible, rest = text.split(":", 1)
                if possible in Callout.palette:
                    label = possible
                    text = rest.strip()
            flowables.append(Callout(label, text, STYLES["Callout"]))
            flowables.append(Spacer(1, 8))
            continue

        numbered = re.match(r"^\d+\.\s+(.*)$", line)
        if numbered:
            flush_paragraph()
            flush_bullets()
            pending_numbered.append(numbered.group(1).strip())
            continue

        if line.startswith("- "):
            flush_paragraph()
            flush_numbered()
            pending_bullets.append(line[2:].strip())
            continue

        pending_paragraph.append(line)

    flush_all()
    return title, subtitle, toc, flowables


def cover(title: str, subtitle: str):
    return [
        Spacer(1, 3.6 * cm),
        Paragraph(title, STYLES["CoverTitle"]),
        Paragraph(subtitle, STYLES["CoverSubtitle"]),
        Table(
            [[Paragraph("Java 21 · Spring Boot · Spring Security · TOTP · JWT · QR Code", STYLES["Body"])]],
            colWidths=[15.2 * cm],
            style=TableStyle([
                ("BACKGROUND", (0, 0), (-1, -1), SOFT),
                ("BOX", (0, 0), (-1, -1), 0.7, LINE),
                ("ALIGN", (0, 0), (-1, -1), "CENTER"),
                ("LEFTPADDING", (0, 0), (-1, -1), 16),
                ("RIGHTPADDING", (0, 0), (-1, -1), 16),
                ("TOPPADDING", (0, 0), (-1, -1), 13),
                ("BOTTOMPADDING", (0, 0), (-1, -1), 13),
            ]),
        ),
        Spacer(1, 1.1 * cm),
        Paragraph(
            "Apostila de estudo baseada no código real do projeto token-device-demo.",
            ParagraphStyle(
                "CoverNote",
                parent=STYLES["Body"],
                alignment=TA_CENTER,
                fontSize=11.2,
                leading=15,
                textColor=MUTED,
            ),
        ),
        Spacer(1, 5.1 * cm),
        HRFlowable(width="100%", color=GREEN, thickness=2),
        Spacer(1, 0.25 * cm),
        Paragraph(
            "Objetivo: entender cada etapa do fluxo para apresentar, responder perguntas e defender as decisões técnicas.",
            ParagraphStyle(
                "CoverGoal",
                parent=STYLES["Body"],
                alignment=TA_CENTER,
                fontName=BOLD_FONT,
                fontSize=11,
                leading=15,
            ),
        ),
        PageBreak(),
    ]


def toc_page(toc: list[str]):
    items = [Paragraph("Sumário", STYLES["H1"])]
    for index, item in enumerate(toc, start=1):
        items.append(Paragraph(f"{index:02d}. {inline_markup(item)}", STYLES["TOC"]))
    items.append(PageBreak())
    return items


def draw_header_footer(canvas, doc):
    canvas.saveState()
    page = canvas.getPageNumber()
    canvas.setStrokeColor(LINE)
    canvas.line(doc.leftMargin, PAGE_HEIGHT - 1.22 * cm, PAGE_WIDTH - doc.rightMargin, PAGE_HEIGHT - 1.22 * cm)
    canvas.setFont(BOLD_FONT, 8)
    canvas.setFillColor(GREEN_DARK)
    canvas.drawString(doc.leftMargin, PAGE_HEIGHT - 0.86 * cm, "Token Device Demo")
    canvas.setFont(BODY_FONT, 8)
    canvas.setFillColor(MUTED)
    canvas.drawRightString(PAGE_WIDTH - doc.rightMargin, PAGE_HEIGHT - 0.86 * cm, "Apostila de estudos")
    canvas.line(doc.leftMargin, 1.18 * cm, PAGE_WIDTH - doc.rightMargin, 1.18 * cm)
    canvas.drawRightString(PAGE_WIDTH - doc.rightMargin, 0.75 * cm, f"Página {page}")
    canvas.restoreState()


def build_pdf():
    generate_diagram()
    md = SOURCE.read_text(encoding="utf-8")
    title, subtitle, toc, body = parse_markdown(md)
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)

    doc = SimpleDocTemplate(
        str(OUTPUT),
        pagesize=A4,
        rightMargin=1.65 * cm,
        leftMargin=1.65 * cm,
        topMargin=1.55 * cm,
        bottomMargin=1.45 * cm,
        title=title,
        author="Token Device Demo",
        subject="Apostila didática sobre TOTP, JWT e autenticação por dispositivos",
    )

    story = []
    story.extend(cover(title, subtitle))
    story.extend(toc_page(toc))
    story.extend(body)
    doc.build(story, onFirstPage=draw_header_footer, onLaterPages=draw_header_footer)


if __name__ == "__main__":
    build_pdf()
    size_kb = OUTPUT.stat().st_size / 1024
    print(f"PDF gerado: {OUTPUT}")
    print(f"Tamanho: {size_kb:.1f} KB")
