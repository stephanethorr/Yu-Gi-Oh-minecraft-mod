#!/bin/bash
# Câble une extension importée (données déjà dans mod/.../data) : <Set>Scripts avec 8 fichiers de lots vides et branchés,
# SealedBoosters, RealDuel, BuiltinCardScripts, test des bots, test de couverture. Relançable (ne double rien).
# Usage : tools/wire-set.sh rgbt "Raging Battle" [lots=ABCDEFGH]     puis, pour les produits spéciaux :
#         tools/wire-set.sh --special sdsc "Spellcaster's Command Structure Deck"   (une ligne de SealedBoosters)
# Ensuite : fuzz FocusFuzzTest à ajouter avec le 1er lot (il faut une carte scriptée).
set -e; cd "$(dirname "$0")/.."
exec python3 - "$@" <<'PY'
import re,sys,os
def sub(path, f):
    s=open(path,encoding='utf-8').read(); t=f(s); open(path,'w',encoding='utf-8').write(t)
def bundled(code, kind, name):
    def f(s):
        i=f'"ygocraft:{code}_{kind}"'
        if i in s: return s
        t,n=re.subn(r'(new Bundled\("ygocraft:[^\n]*"\))\);\n', lambda m:f'{m[1]},\n            new Bundled({i}, "{name}"));\n', s, count=1)
        assert n==1, 'fin de BUNDLED introuvable'; return t
    sub('core/src/main/java/com/ygocraft/core/booster/SealedBoosters.java', f)
a=sys.argv[1:]
if a[0]=='--special': bundled(a[1],'special',a[2]); sys.exit()
n,name=a[0],a[1]; lots=a[2] if len(a)>2 else 'ABCDEFGH'; C=n.capitalize(); N=n.upper()
bundled(n,'classic',name)
d=f'engine/src/main/java/com/ygocraft/cards/{n}'; os.makedirs(d,exist_ok=True)
reg=f'com.ygocraft.cards.{n}.{C}Scripts.registerAll'
if not os.path.exists(f'{d}/{C}Scripts.java'):
    open(f'{d}/{C}Scripts.java','w').write(f'''package com.ygocraft.cards.{n};

import com.ygocraft.engine.effect.CardScriptRegistry;

/** {name}. Un fichier par lot. */
public final class {C}Scripts {{
    private {C}Scripts() {{}}

    public static void registerAll(CardScriptRegistry r) {{
'''+''.join(f'        {C}Scripts{x}.register(r);\n' for x in lots)+'    }\n}\n')
    for x in lots:
        open(f'{d}/{C}Scripts{x}.java','w').write(f'''package com.ygocraft.cards.{n};

import com.ygocraft.engine.effect.CardScriptRegistry;

/** {name}, lot {x}. */
final class {C}Scripts{x} {{
    private {C}Scripts{x}() {{}}

    static void register(CardScriptRegistry r) {{
    }}
}}
''')
def after_last(var):
    def f(s):
        if reg in s: return s
        m=list(re.finditer(rf'([ \t]*)com\.ygocraft\.cards\.\w+\.\w+Scripts\.registerAll\({var}\);\n',s))[-1]
        return s[:m.end()]+f'{m[1]}{reg}({var});\n'+s[m.end():]
    return f
def add_set(s, pat):
    return re.sub(pat, lambda m: m[0] if f'"{n}"' in m[0] else m[1]+f', "{n}"'+m[2], s, count=1)
T='core/src/test/java/com/ygocraft/core'
sub(f'{T}/RealDuel.java', lambda s: after_last('scripts')(add_set(s, r'(SETS = \{[^}]*)(\})')))
sub('mod/src/main/java/com/ygocraft/mod/builtin/BuiltinCardScripts.java', after_last('registry'))
def bots(s):
    s=after_last('scripts')(add_set(s, r'(loadSets\(withSpecials\("lob", "mrd", "mrl"[^)]*)(\)\))'))
    k=len(re.search(r'loadSets\(withSpecials\(("lob", "mrd", "mrl"[^)]*)\)\)',s)[1].split(','))
    return re.sub(r'\(\w+\)( : 50 duels entre bots avec les )\d+', lambda m:f'({N}){m[1]}{k}', s)
sub(f'{T}/LobDataAndBotTest.java', bots)
src=open(f'{T}/CsocScriptCoverageTest.java',encoding='utf-8').read()
open(f'{T}/{C}ScriptCoverageTest.java','w',encoding='utf-8').write(src.replace('csoc',n).replace('CSOC',N).replace('Csoc',C))
PY
