#!/usr/bin/env python3
"""Static mixin-target verifier for Effect against the true vanilla 26.2 sources.

Compares every @Mixin target, `method = "..."` reference, @At target string,
and @Shadow field against a vanilla 26.2 source dump (MFSCelebrate/
MCRe-NoiseFarlandsJava branch 26.2-Permanent — matches the vanilla line
numbers visible in the Forge/NeoForge 26.2 patches; files with fork-local
modifications carry a "MCRe" marker and should be cross-checked against the
loader patches when our hooks fall inside a modified region).

Usage: python3 tools/verify_targets.py [path-to-vanilla-src]
Exits non-zero when a target cannot be accounted for.
"""
import os, re, sys, json

DEFAULT_ROOT = "/tmp/true262/MCRe-NoiseFarlandsJava-26.2-Permanent/src/common"
PRIM = {"I": "int", "J": "long", "D": "double", "F": "float", "Z": "boolean",
        "B": "byte", "S": "short", "C": "char", "V": "void"}
SKIP_OWNERS = ("java.", "javax.", "it.unimi.", "com.llamalad7.", "org.joml.",
               "org.slf4j.", "com.mojang.", "org.spongepowered.", "net.fabricmc.")


def cls_path(root, fqn):
    return os.path.join(root, fqn.replace(".", "/") + ".java")


def load_class(root, fqn):
    p = cls_path(root, fqn)
    if os.path.exists(p):
        return open(p).read(), p
    if "$" in fqn:  # nested classes live inside the outer source file
        p = cls_path(root, fqn.split("$")[0])
        if os.path.exists(p):
            return open(p).read(), p
    return None, p


def desc_params(desc):
    out, i = [], 0
    while i < len(desc):
        dims = 0
        while i < len(desc) and desc[i] == "[":
            dims += 1; i += 1
        c = desc[i]
        if c == "L":
            j = desc.index(";", i)
            name = desc[i + 1:j].split("/")[-1]; i = j + 1
        else:
            name = PRIM.get(c, c); i += 1
        out.append(name + "[]" * dims)
    return out


def simple_decl(p):
    p = p.replace("final ", "").strip()
    p = re.sub(r'@\w+\s+', '', p).replace("@Nullable ", "").strip()
    toks = p.split()
    t = toks[-2] if len(toks) >= 2 else (toks[-1] if toks else "")
    t = re.sub(r'<.*>', '', t)
    return t.split(".")[-1] + ("[]" if ("[]" in p or "..." in p) else "")


def find_method(src, name, params=None):
    # 1) declarations with an access modifier
    for m in re.finditer(r'(?m)^[\s]*((?:public|protected|private|static|final)[\w\s\[\]<>,@?&]*?)\b'
                         + re.escape(name) + r'\s*\(([^)]*)\)', src):
        head, plist = m.group(1), m.group(2)
        if params is None:
            return m
        ps = [simple_decl(x) for x in plist.split(",") if x.strip()]
        ps = resolve_typevars(head, ps)
        if ps == params:
            return m
    if params is None:
        return None
    # 2) interface/default methods written without a modifier
    for m in re.finditer(r'(?m)^[\s]*([\w<>\[\], @]*?)\b' + re.escape(name) + r'\s*\(([^)]*)\)\s*\{', src):
        head, plist = m.group(1), m.group(2)
        ps = [simple_decl(x) for x in plist.split(",") if x.strip()]
        ps = resolve_typevars(head, ps)
        if ps == params:
            return m
    return None


def resolve_typevars(decl_head, params):
    """Map generic type variables (e.g. <T extends LayoutElement>) to their
    bounds so erased bytecode descriptors can be compared with the source."""
    bounds = {}
    for g in re.findall(r'<([^<>]+)>', decl_head):
        for piece in g.split(","):
            piece = piece.strip()
            if "extends" in piece:
                var, bound = piece.split("extends", 1)
                bounds[var.strip()] = bound.strip().split("<")[0].split(".")[-1]
    return [bounds.get(p, p) for p in params]


def superclasses(src):
    out = []
    m = re.search(r'(?:class|interface|enum)\s+\w+(?:<[^>]*>)?\s+extends\s+([\w.]+)', src)
    if m:
        out.append(m.group(1))
    m2 = re.search(r'\bimplements\s+([\w.,\s<>]+)\{', src)
    if m2:
        for part in m2.group(1).split(","):
            part = part.strip().split("<")[0]
            if part:
                out.append(part)
    return out


def has_method_walkable(root, start_fqn, start_src, name, params):
    """find_method on the class, then walk superclasses (up to 4 hops)."""
    if params is None:
        if find_method(start_src, name):
            return True
    elif find_method(start_src, name, params):
        return True
    fqn, src, hops = start_fqn, start_src, 0
    while hops < 4:
        supers = superclasses(src)
        found = None
        for s in supers:
            s_fqn = resolve_fqn(s, fqn, root)
            s_src, _ = load_class(root, s_fqn)
            if not s_src:
                continue
            hit = find_method(s_src, name) if params is None else find_method(s_src, name, params)
            if hit:
                return True
            found = (s_fqn, s_src)
            break
        if not found:
            return False
        fqn, src = found
        hops += 1
    return False



_INDEX = None


def _build_index(root):
    global _INDEX
    _INDEX = {}
    for dirpath, _dirs, files in os.walk(root):
        for f in files:
            if f.endswith(".java"):
                rel = os.path.relpath(os.path.join(dirpath, f[:-5]), root)
                _INDEX.setdefault(f[:-5], rel.replace(os.sep, "."))
    return _INDEX


def resolve_fqn(simple_or_fqn, context_fqn, root=None):
    if "." in simple_or_fqn:
        return simple_or_fqn
    if root is not None:
        idx = _INDEX if _INDEX is not None else _build_index(root)
        if simple_or_fqn in idx:
            return idx[simple_or_fqn]
    pkg = context_fqn.rsplit(".", 1)[0] if "." in context_fqn else context_fqn
    return pkg + "." + simple_or_fqn


def simple_name(fqn):
    return fqn.split(".")[-1].split("$")[-1]



def main():
    root = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_ROOT
    if not os.path.isdir(root):
        print("vanilla sources not found:", root); sys.exit(2)
    base = os.path.join(os.path.dirname(__file__), "..", "src/main/java/dev/effect/mixin/client/")
    mixins = json.load(open("src/main/resources/effect.client.mixins.json"))["mixins"]
    fails, oks = [], 0
    for mx in mixins:
        src = open(base + mx + ".java").read()
        ns = re.sub(r'//.*', '', src)
        imports = {m.group(2): m.group(1) + "." + m.group(2)
                   for m in re.finditer(r'import\s+([\w.]+)\.(\w+)\s*;', ns)}
        tm = re.search(r'@Mixin\(targets\s*=\s*"([\w.$]+)"\)', ns)
        if tm:
            tgt_fqn = tm.group(1)
        else:
            tm = re.search(r'@Mixin\(([\w.]+)\.class\)', ns)
            if not tm:
                fails.append(f"{mx}: no @Mixin target"); continue
            tgt_fqn = imports.get(tm.group(1), tm.group(1))
        tsrc, _ = load_class(root, tgt_fqn)
        if tsrc is None:
            fails.append(f"{mx}: TARGET NOT IN VANILLA DUMP: {tgt_fqn}"); continue
        for mm in re.finditer(r'method\s*=\s*"([^"]+)"', ns):
            mname = mm.group(1).split("(")[0]
            if mname.startswith("lambda$"):
                oks += 1; continue  # synthetic: only exists post-compile
            if mname == "<init>":
                if re.search(r'(?:public|protected|private)\s+' + re.escape(simple_name(tgt_fqn)) + r'\s*\(', tsrc):
                    oks += 1
                else:
                    fails.append(f"{mx}: ctor of {simple_name(tgt_fqn)} not found")
                continue
            if find_method(tsrc, mname):
                oks += 1
            else:
                fails.append(f"{mx}: method '{mname}' NOT in {tgt_fqn.split('$')[-1]}")
        for am in re.finditer(r'target\s*=\s*"([^"]+)"', ns):
            tgt = am.group(1)
            m2 = re.match(r'L([\w/$]+);([\w$<>]+)\(([^)]*)\)\S+$', tgt)
            if m2:
                owner = m2.group(1).replace("/", ".")
                cname, desc = m2.group(2), m2.group(3)
                if cname == "<init>" or owner.startswith(SKIP_OWNERS) or owner.startswith("dev.effect"):
                    oks += 1; continue
                osrc, _ = load_class(root, owner)
                if osrc is None:
                    fails.append(f"{mx}: @At OWNER missing: {owner}.{cname}"); continue
                if has_method_walkable(root, owner, osrc, cname, desc_params(desc)):
                    oks += 1
                else:
                    fails.append(f"{mx}: @At {owner.split('$')[-1]}.{cname}({desc}) NOT matched")
                continue
            m3 = re.match(r'L([\w/$]+);(\w+):(\S+)$', tgt)
            if m3:
                owner = m3.group(1).replace("/", ".")
                osrc, _ = load_class(root, owner)
                if osrc is None:
                    fails.append(f"{mx}: @At FIELD owner missing: {owner}.{m3.group(2)}"); continue
                if not re.search(r'\b' + re.escape(m3.group(2)) + r'\s*[;=]', osrc):
                    fails.append(f"{mx}: @At FIELD {owner.split('$')[-1]}.{m3.group(2)} missing")
                oks += 1; continue
            if tgt.startswith("("):
                oks += 1; continue  # NEW target: descriptor-only
            fails.append(f"{mx}: UNPARSED @At: {tgt}")
        for sm in re.finditer(r'@Shadow(?:(?!@)[\s\S]){0,200}?;', ns):
            span = sm.group(0)
            if "(" in span:
                mm = re.search(r'\b(\w+)\s*\(', span)
                if mm and mm.group(1) not in ("if", "for", "while", "switch", "catch"):
                    # @Shadow must be declared IN the target class itself:
                    # Mixin does not resolve shadows against superclasses
                    # ("was not located in the target class" at apply time).
                    if find_method(tsrc, mm.group(1)):
                        oks += 1
                    else:
                        fails.append(f"{mx}: @Shadow method '{mm.group(1)}()' not declared in {tgt_fqn.split('$')[-1]} (superclass members need an accessor)")
                continue
            fm = re.search(r'\b(\w+)\s*;$', span)
            if fm:
                field = fm.group(1)
                if re.search(r'\b' + re.escape(field) + r'\s*[;=]', tsrc):
                    oks += 1
                else:
                    fails.append(f"{mx}: @Shadow field '{field}' not in {tgt_fqn.split('$')[-1]}")

        # @Accessor/@Invoker with an explicit member name: the member must be
        # declared in the target class (accessors target the declaring class).
        for am in re.finditer(r'@(?:Accessor|Invoker)\(\s*"([^"]+)"\s*\)', ns):
            name = am.group(1)
            if re.search(r'\b' + re.escape(name) + r'\s*[;(]', tsrc):
                oks += 1
            else:
                fails.append(f"{mx}: @Accessor/@Invoker '{name}' not declared in {tgt_fqn.split('$')[-1]}")

    print(f"verify_targets: OK {oks}, FAIL {len(fails)}")
    for f in fails:
        print("   ", f)
    sys.exit(1 if fails else 0)


def mname_ok(src, name):
    return re.search(r'\b' + re.escape(name) + r'\s*\(', src) is not None


if __name__ == "__main__":
    main()
