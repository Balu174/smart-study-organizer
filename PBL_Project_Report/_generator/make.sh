set -e
D=/home/user/smart-study-organizer/PBL_Project_Report
G=/tmp/claude-0/s/320036265678/scratchpad/gen
cd $G
python3 build_report.py $D ${1:-}
soffice --headless --convert-to pdf --outdir $D $D/PBL_Final_Report.docx >/dev/null 2>&1
python3 pages.py $D/PBL_Final_Report.pdf $G/build_meta.json $G/pages_out.json
