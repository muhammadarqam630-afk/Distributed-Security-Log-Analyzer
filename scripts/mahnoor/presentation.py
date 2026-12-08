"""Populate the existing PowerPoint template with observed session values; no extra dependencies."""
import zipfile, pathlib
from xml.sax.saxutils import escape


def generate(template,output,values):
    template,output=pathlib.Path(template),pathlib.Path(output)
    with zipfile.ZipFile(template) as src,zipfile.ZipFile(output,'w',zipfile.ZIP_DEFLATED) as dst:
        seen=set()
        for item in src.infolist():
            data=src.read(item.filename)
            if item.filename.startswith('ppt/slides/slide') and item.filename.endswith('.xml'):
                text=data.decode('utf-8')
                for name,value in values.items():
                    token='__'+name+'__'
                    if token in text:seen.add(name);text=text.replace(token,escape(str(value)))
                data=text.encode('utf-8')
            dst.writestr(item,data)
    if seen!=set(values):raise ValueError(f'PowerPoint template tokens missing: {set(values)-seen}')
    with zipfile.ZipFile(output) as archive:
        if archive.testzip() is not None:raise ValueError('Invalid output PowerPoint')
