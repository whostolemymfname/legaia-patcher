"""Build or verify Mistfall with installed Android SDK tools, no Gradle or downloads."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from zipfile import ZipFile, ZIP_DEFLATED, ZIP_STORED

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
APP = ROOT / 'dist/Mistfall.apk'
EDITOR = ROOT / 'dist/Mistfall-Thor.html'
MANIFEST = HERE / 'AndroidManifest.xml'
ANDROID = '{http://schemas.android.com/apk/res/android}'
RELEASE_CERT = 'e773ec545d2192deaab05bc76e20aae4dd59e37cbf0af6ccf716a7d69c4b34b4'


def run(*args, capture=False):
    return subprocess.run(args, cwd=ROOT, check=True, text=True,
                          stdout=subprocess.PIPE if capture else None).stdout


def check(condition, message):
    if not condition:
        raise SystemExit(message)


def verify(path, tool, official=True):
    meta = ET.parse(MANIFEST).getroot().attrib
    version = json.loads((ROOT/'version.json').read_text())['version']
    check(meta[ANDROID+'versionName'] == version, 'Manifest and editor versions differ')
    info = run(*tool('aapt'), 'dump', 'badging', path, capture=True)
    for key in ["name='com.mistfall.legaia.preview'", "versionName='"+version+"'",
                "versionCode='"+meta[ANDROID+'versionCode']+"'", "application-label:'Mistfall Preview'",
                "launchable-activity: name='com.mistfall.legaia.MainActivity'",
                "sdkVersion:'26'", "targetSdkVersion:'34'"]:
        check(key in info, 'Missing package metadata '+key)
    check([line.strip() for line in info.splitlines() if line.startswith('uses-permission')] ==
          ["uses-permission: name='android.permission.INTERNET'"], 'Unexpected permissions')
    with ZipFile(path) as package:
        check(package.testzip() is None, 'APK archive error')
        check(package.read('assets/Mistfall-Thor.html') == EDITOR.read_bytes(), 'Editor mismatch')
        check(package.read('classes.dex').startswith(b'dex\n'), 'Missing DEX program')
        check(package.getinfo('resources.arsc').compress_type == ZIP_STORED, 'Compressed resources')
        check(len(package.namelist()) == len(set(package.namelist())), 'Duplicate files')
        check(all(n in ('AndroidManifest.xml', 'classes.dex', 'resources.arsc',
                        'assets/Mistfall-Thor.html', 'res/drawable/mistfall.png')
                  or n.startswith('META-INF/') for n in package.namelist()), 'Unexpected file in APK')
    run(*tool('zipalign'), '-c', '4', path)
    report = run(*tool('apksigner'), 'verify', '--verbose', '--print-certs', path, capture=True)
    if official:
        check('Signer #1 certificate SHA-256 digest: '+RELEASE_CERT in report and
              'Number of signers: 1' in report, 'Expected the original Mistfall signing key')
    print(report.splitlines()[0], version, 'with matching offline editor and launcher')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--sdk', default=os.getenv('ANDROID_HOME') or os.getenv('ANDROID_SDK_ROOT'))
    parser.add_argument('--build-tools', default='34.0.0')
    parser.add_argument('--keystore', type=Path)
    parser.add_argument('--password-file', type=Path)
    parser.add_argument('--verify', action='store_true', help='Check dist/Mistfall.apk only')
    parser.add_argument('--local', action='store_true', help='Build android/build/local.apk with a test key')
    args = parser.parse_args()
    if not args.sdk:
        parser.error('Set ANDROID_HOME or pass --sdk')
    sdk = Path(args.sdk).resolve()
    tools = sdk / 'build-tools' / args.build_tools
    jar = sdk / 'platforms/android-34/android.jar'

    def tool(name):
        suffix = ('.bat' if name in ('d8', 'apksigner') else '.exe') if os.name == 'nt' else ''
        return [tools/(name+suffix)]

    if args.verify:
        verify(APP, tool)
        return
    if not args.keystore or not args.password_file:
        parser.error('Use --keystore and --password-file, with alias mistfall')
    key, password = args.keystore.resolve(), args.password_file.resolve()
    check(all(p.is_file() and ROOT not in p.parents for p in [key, password]),
          'Use existing private signing files outside the working tree')
    run(sys.executable, ROOT/'build.py')
    run('node', 'test.cjs')
    run('node', 'card-test.cjs')
    run('node', 'starters.cjs')
    run('node', 'interaction-test.cjs')
    out = HERE/'build/local.apk' if args.local else APP
    out.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=out.parent) as tmp:
        stage = Path(tmp)
        tests = stage/'unit-tests'
        tests.mkdir()
        run('javac', '-encoding', 'UTF-8', '-d', tests,
            HERE/'src/com/mistfall/legaia/ManagedProfile.java', HERE/'tests/ManagedProfileTest.java')
        run('java', '-cp', tests, 'com.mistfall.legaia.ManagedProfileTest')
        assets, classes = stage/'assets', stage/'classes'
        assets.mkdir()
        classes.mkdir()
        (assets/EDITOR.name).write_bytes(EDITOR.read_bytes())
        run('javac', '-source', '8', '-target', '8', '-encoding', 'UTF-8',
            '-bootclasspath', jar, '-d', classes, *sorted((HERE/'src').rglob('*.java')))
        run(*tool('d8'), '--min-api', '26', '--lib', jar, '--output', stage,
            *sorted(classes.rglob('*.class')))
        raw, aligned, signed = stage/'raw.apk', stage/'aligned.apk', stage/'signed.apk'
        run(*tool('aapt'), 'package', '-f', '-I', jar, '-M', MANIFEST,
            '-S', HERE/'res', '-A', assets, '-F', raw)
        with ZipFile(raw, 'a', compression=ZIP_DEFLATED) as package:
            package.write(stage/'classes.dex', 'classes.dex')
        run(*tool('zipalign'), '-f', '4', raw, aligned)
        run(*tool('apksigner'), 'sign', '--ks', key, '--ks-key-alias', 'mistfall',
            '--ks-pass', 'file:'+str(password), '--out', signed, aligned)
        verify(signed, tool, official=not args.local)
        signed.replace(out)
    print('Built', out)


if __name__ == '__main__':
    main()
