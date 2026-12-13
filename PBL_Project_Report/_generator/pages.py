import json, re, subprocess, sys
pdf, meta_path, out = sys.argv[1:4]
meta = json.load(open(meta_path))
n = int(re.search(r"Pages:\s+(\d+)", subprocess.run(["pdfinfo", pdf], capture_output=True, text=True).stdout).group(1))
pages = []  # (arabic number, text)
for i in range(1, n + 1):
    t = subprocess.run(["pdftotext", "-layout", "-f", str(i), "-l", str(i), pdf, "-"], capture_output=True, text=True).stdout
    m = re.search(r"Page No\.\s*(\d+)", t)
    if m:
        pages.append((int(m.group(1)), t))
def norm(x): return re.sub(r"\s+", " ", x).strip()
def find(pat, start):
    for idx in range(start, len(pages)):
        for line in pages[idx][1].splitlines():
            if re.match(pat, norm(line)):
                return idx
    raise SystemExit(f"not found: {pat}")
cur = 0; found = []
for level, label, text in meta["headings"]:
    if level == 8: continue
    if level == 0 and label:
        pat = re.escape(label) + r"$"
    elif level == 0:
        pat = re.escape(text.upper()) + r"$"
    elif level == 1:
        pat = re.escape(norm(text))
    else:
        pat = re.escape(f"Figure {label}:")
    cur = find(pat, cur); found.append((level, label, text, pages[cur][0]))
tabs = []
for label, cap in meta["tabs"]:
    idx = find(re.escape(f"Table {label}:"), 0); tabs.append([f"Table {label}", cap, pages[idx][0]])
last = pages[-1][0]
starts = [f for f in found if f[0] == 0]
toc = []
for k, (level, label, text, p) in enumerate(starts):
    end = (starts[k + 1][3] - 1) if k + 1 < len(starts) else last
    rng = str(p) if end <= p else f"{p}-{end}"
    toc.append(["ch", label.replace("CHAPTER ", ""), text, rng])
    if label:
        for f in found:
            if f[0] == 1 and f[2].startswith(label.replace("CHAPTER ", "") + "."):
                toc.append(["sec", "", f[2], str(f[3])])
figs = [[f"Figure {f[1]}", f[2], f[3]] for f in found if f[0] == 9]
json.dump({"toc": toc, "figs": figs, "tabs": tabs, "main_pages": last, "pdf_pages": n}, open(out, "w"), indent=1)
print("pdf pages", n, "main pages", last, "figs", len(figs), "tabs", len(tabs))
