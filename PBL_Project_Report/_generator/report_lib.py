"""Small helpers on top of python-docx for an academic report layout."""
import re
from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK, WD_LINE_SPACING
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Pt, Cm, RGBColor, Inches

FONT = "Times New Roman"
J, C, L, R = WD_ALIGN_PARAGRAPH.JUSTIFY, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.RIGHT
RULE_COLOR = "7B1C1C"


def set_font(run, size=12, bold=None, italic=None, color=None, name=FONT):
    run.font.name = name
    rpr = run._element.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = OxmlElement("w:rFonts")
        rpr.append(rfonts)
    for k in ("w:ascii", "w:hAnsi", "w:cs", "w:eastAsia"):
        rfonts.set(qn(k), name)
    run.font.size = Pt(size)
    if bold is not None:
        run.bold = bold
    if italic is not None:
        run.italic = italic
    if color:
        run.font.color.rgb = RGBColor.from_string(color)


PH = re.compile(r"\[(?!Online\])[^\]\d\s][^\]]*\]")


def fix_widths(t, widths_cm):
    tblpr = t._tbl.tblPr
    for tag in ("w:tblW", "w:tblLayout"):
        for e in tblpr.findall(qn(tag)):
            tblpr.remove(e)
    tw = OxmlElement("w:tblW"); tw.set(qn("w:w"), str(int(sum(widths_cm) * 567))); tw.set(qn("w:type"), "dxa")
    style = tblpr.find(qn("w:tblStyle"))
    if style is not None:
        style.addnext(tw)
    else:
        tblpr.insert(0, tw)
    lay = OxmlElement("w:tblLayout"); lay.set(qn("w:type"), "fixed")
    anchor = tblpr.find(qn("w:jc"))
    (anchor if anchor is not None else tw).addnext(lay)
    grid = t._tbl.tblGrid
    for gc, w in zip(grid.findall(qn("w:gridCol")), widths_cm):
        gc.set(qn("w:w"), str(int(w * 567)))
    for row in t.rows:
        for c, w in zip(row.cells, widths_cm):
            c.width = Cm(w)


class Report:
    def __init__(self):
        self.doc = Document()
        st = self.doc.styles["Normal"]
        st.font.name = FONT
        st.font.size = Pt(12)
        st.element.rPr.rFonts.set(qn("w:eastAsia"), FONT)
        s = self.doc.sections[0]
        s.page_height, s.page_width = Cm(29.7), Cm(21.0)
        self._margins(s)
        self.fig_no = {}
        self.tab_no = {}
        self.headings = []  # (level, text) for the contents page

    # ---------- layout ----------
    def _margins(self, s):
        s.top_margin, s.bottom_margin = Cm(2.5), Cm(2.2)
        s.left_margin, s.right_margin = Cm(3.0), Cm(2.2)
        s.header_distance, s.footer_distance = Cm(1.1), Cm(1.0)

    def new_section(self, fmt=None, start=None):
        s = self.doc.add_section(WD_SECTION.NEW_PAGE)
        self._margins(s)
        for b in s._sectPr.findall(qn("w:pgBorders")):
            s._sectPr.remove(b)
        for part in (s.header, s.footer, s.first_page_header, s.first_page_footer):
            part.is_linked_to_previous = False
        if fmt:
            pg = OxmlElement("w:pgNumType")
            pg.set(qn("w:fmt"), fmt)
            if start is not None:
                pg.set(qn("w:start"), str(start))
            s._sectPr.append(pg)
        return s

    def page_border(self, section):
        b = OxmlElement("w:pgBorders")
        b.set(qn("w:offsetFrom"), "page")
        for side in ("top", "left", "bottom", "right"):
            e = OxmlElement(f"w:{side}")
            e.set(qn("w:val"), "double")
            e.set(qn("w:sz"), "12")
            e.set(qn("w:space"), "24")
            e.set(qn("w:color"), "000000")
            b.append(e)
        # pgBorders must come before pgNumType/cols etc.: insert after pgMar
        mar = section._sectPr.find(qn("w:pgMar"))
        mar.addnext(b)

    @staticmethod
    def _bottom_rule(p, color=RULE_COLOR, sz="18"):
        ppr = p._p.get_or_add_pPr()
        bdr = OxmlElement("w:pBdr")
        e = OxmlElement("w:bottom")
        e.set(qn("w:val"), "thinThickSmallGap")
        e.set(qn("w:sz"), sz)
        e.set(qn("w:space"), "1")
        e.set(qn("w:color"), color)
        bdr.append(e)
        ppr.append(bdr)

    @staticmethod
    def _top_rule(p, color=RULE_COLOR, sz="18"):
        ppr = p._p.get_or_add_pPr()
        bdr = OxmlElement("w:pBdr")
        e = OxmlElement("w:top")
        e.set(qn("w:val"), "thickThinSmallGap")
        e.set(qn("w:sz"), sz)
        e.set(qn("w:space"), "1")
        e.set(qn("w:color"), color)
        bdr.append(e)
        ppr.append(bdr)

    @staticmethod
    def _field(run, instr):
        f1 = OxmlElement("w:fldChar"); f1.set(qn("w:fldCharType"), "begin")
        it = OxmlElement("w:instrText"); it.set(qn("xml:space"), "preserve"); it.text = instr
        f2 = OxmlElement("w:fldChar"); f2.set(qn("w:fldCharType"), "separate")
        t = OxmlElement("w:t"); t.text = "1"
        f3 = OxmlElement("w:fldChar"); f3.set(qn("w:fldCharType"), "end")
        for e in (f1, it, f2, t, f3):
            run._r.append(e)

    def main_header_footer(self, section, header_text, footer_left, footer_mid):
        hp = section.header.paragraphs[0]
        hp.text = ""
        r = hp.add_run(header_text)
        set_font(r, 11, italic=True)
        self._bottom_rule(hp)
        fp = section.footer.paragraphs[0]
        fp.text = ""
        self._top_rule(fp)
        pf = fp.paragraph_format
        pf.tab_stops.add_tab_stop(Cm(7.9), alignment=WD_ALIGN_PARAGRAPH.CENTER)
        pf.tab_stops.add_tab_stop(Cm(15.8), alignment=WD_ALIGN_PARAGRAPH.RIGHT)
        for txt in (footer_left, "\t" + footer_mid, "\tPage No. "):
            set_font(fp.add_run(txt), 11)
        r = fp.add_run()
        set_font(r, 11)
        self._field(r, "PAGE")

    def roman_footer(self, section):
        fp = section.footer.paragraphs[0]
        fp.alignment = C
        r = fp.add_run()
        set_font(r, 11)
        self._field(r, "PAGE")

    # ---------- text ----------
    def para(self, text="", size=12, align=J, bold=False, italic=False, after=6, before=0, line=1.5, indent=None,
             keep_next=False, color=None, first_line=None):
        p = self.doc.add_paragraph()
        p.alignment = align
        pf = p.paragraph_format
        pf.space_after, pf.space_before = Pt(after), Pt(before)
        pf.line_spacing = line
        if indent is not None:
            pf.left_indent = Cm(indent)
        if first_line is not None:
            pf.first_line_indent = Cm(first_line)
        pf.keep_with_next = keep_next
        self.runs(p, text, size, bold, italic, color)
        return p

    @staticmethod
    def runs(p, text, size=12, bold=False, italic=False, color=None):
        # **bold**, *italic*, `code`
        for tok in re.split(r"(\*\*[^*]+\*\*|`[^`]+`|(?<!\*)\*[^*]+\*(?!\*)|\[(?!Online\])[^\]\d\s][^\]]*\])", text):
            if not tok:
                continue
            if PH.fullmatch(tok):
                set_font(p.add_run(tok), size, bold=True, italic=italic, color="C00000")
            elif tok.startswith("**"):
                set_font(p.add_run(tok[2:-2]), size, bold=True, italic=italic, color=color)
            elif tok.startswith("`"):
                set_font(p.add_run(tok[1:-1]), size - 1, bold=bold, italic=italic, color=color, name="Courier New")
            elif tok.startswith("*"):
                set_font(p.add_run(tok[1:-1]), size, bold=bold, italic=True, color=color)
            else:
                set_font(p.add_run(tok), size, bold=bold, italic=italic, color=color)

    def bullets(self, items, size=12, indent=1.0, line=1.4, numbered=False):
        for i, it in enumerate(items, 1):
            p = self.doc.add_paragraph()
            p.alignment = J
            pf = p.paragraph_format
            pf.left_indent = Cm(indent + 0.6)
            pf.first_line_indent = Cm(-0.6)
            pf.space_after = Pt(3)
            pf.line_spacing = line
            pf.tab_stops.add_tab_stop(Cm(indent + 0.6))
            set_font(p.add_run((f"{i}." if numbered else "•") + "\t"), size)
            self.runs(p, it, size)

    def page_break(self):
        p = self.doc.add_paragraph()
        p.paragraph_format.space_after = Pt(0)
        p.add_run().add_break(WD_BREAK.PAGE)

    def chapter(self, num, title, first=False):
        if not first:
            self.page_break()
        p = self.para(f"CHAPTER {num}", size=16, align=L, bold=True, after=4, line=1.15, keep_next=True)
        self.para(title.upper(), size=16, align=C, bold=True, after=14, line=1.15, keep_next=True)
        self.headings.append((0, f"CHAPTER {num}", title))

    def unnumbered_title(self, title, newpage=True):
        if newpage:
            self.page_break()
        self.para(title.upper(), size=16, align=C, bold=True, after=14, line=1.15, keep_next=True)
        self.headings.append((0, "", title))

    def h1(self, text):
        self.para(text, size=14, align=L, bold=True, before=10, after=6, line=1.15, keep_next=True)
        self.headings.append((1, "", text))

    def h2(self, text):
        self.para(text, size=12.5, align=L, bold=True, before=6, after=4, line=1.15, keep_next=True)

    def equation(self, text):
        self.para(text, size=12, align=C, italic=True, before=4, after=8, line=1.2)

    # ---------- figures & tables ----------
    def figure(self, key, path, caption, width_cm=15.5, chapter="4"):
        n = sum(1 for k in self.fig_no if k.startswith(chapter + ".")) + 1
        label = f"{chapter}.{n}"
        self.fig_no[label] = key
        p = self.doc.add_paragraph()
        p.alignment = C
        p.paragraph_format.space_before = Pt(6)
        p.paragraph_format.keep_with_next = True
        p.add_run().add_picture(path, width=Cm(width_cm))
        c = self.para("", size=11, align=C, after=10, line=1.15)
        set_font(c.add_run(f"Figure {label}: "), 11, bold=True, italic=True)
        set_font(c.add_run(caption), 11, italic=True)
        self.headings.append((9, label, caption))
        return label

    def table(self, headers, rows, widths_cm, caption, chapter, size=10.5, align_center_cols=()):
        n = sum(1 for k in self.tab_no if k.startswith(chapter + ".")) + 1
        label = f"{chapter}.{n}"
        self.tab_no[label] = caption
        c = self.para("", size=11, align=C, before=6, after=4, line=1.15, keep_next=True)
        set_font(c.add_run(f"Table {label}: "), 11, bold=True, italic=True)
        set_font(c.add_run(caption), 11, italic=True)
        t = self.doc.add_table(rows=1, cols=len(headers))
        t.style = "Table Grid"
        t.alignment = WD_TABLE_ALIGNMENT.CENTER
        t.autofit = False
        for i, h in enumerate(headers):
            cell = t.rows[0].cells[i]
            cell.width = Cm(widths_cm[i])
            cp = cell.paragraphs[0]
            cp.alignment = C
            set_font(cp.add_run(h), size, bold=True)
            shd = OxmlElement("w:shd"); shd.set(qn("w:val"), "clear"); shd.set(qn("w:color"), "auto"); shd.set(qn("w:fill"), "E7E6E6")
            cell._tc.get_or_add_tcPr().append(shd)
        # repeat header row on new pages
        trpr = t.rows[0]._tr.get_or_add_trPr()
        th = OxmlElement("w:tblHeader"); th.set(qn("w:val"), "true"); trpr.append(th)
        for row in rows:
            cells = t.add_row().cells
            for i, v in enumerate(row):
                cells[i].width = Cm(widths_cm[i])
                cp = cells[i].paragraphs[0]
                cp.alignment = C if i in align_center_cols else L
                cp.paragraph_format.line_spacing = 1.1
                self.runs(cp, str(v), size)
        # cell margins
        tblpr = t._tbl.tblPr
        mar = OxmlElement("w:tblCellMar")
        for side in ("top", "bottom"):
            e = OxmlElement(f"w:{side}"); e.set(qn("w:w"), "40"); e.set(qn("w:type"), "dxa"); mar.append(e)
        for side in ("left", "right"):
            e = OxmlElement(f"w:{side}"); e.set(qn("w:w"), "90"); e.set(qn("w:type"), "dxa"); mar.append(e)
        tblpr.append(mar)
        fix_widths(t, widths_cm)
        for row in t.rows[:-1]:
            for c in row.cells:
                for cp in c.paragraphs:
                    cp.paragraph_format.keep_with_next = len(t.rows) <= 14
        self.para("", after=4, line=1.0)
        self.headings.append((8, label, caption))
        return label
