"""Build or verify Mistfall with Android SDK and NDK tools, fetching a pinned SwanStation source archive."""
import argparse
import hashlib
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
EDITOR = HERE / 'build/ui/Mistfall.html'
MATERIALS = HERE / 'materials/rim-elm.luma'
MANIFEST = HERE / 'AndroidManifest.xml'
LAUNCHER = HERE / 'res/drawable-nodpi/mistfall_play.webp'
ANDROID = '{http://schemas.android.com/apk/res/android}'
WORDMARK = HERE / 'res/drawable-nodpi/mistfall_wordmark.webp'
RELEASE_CERT = 'e773ec545d2192deaab05bc76e20aae4dd59e37cbf0af6ccf716a7d69c4b34b4'


def run(*args, capture=False):
    return subprocess.run(args, cwd=ROOT, check=True, text=True,
                          stdout=subprocess.PIPE if capture else None).stdout


def check(condition, message):
    if not condition:
        raise SystemExit(message)


NATIVE = ('lib/arm64-v8a/libswancore.so', 'lib/arm64-v8a/libmistfall.so')


def verify(path, tool, official=True):
    meta = ET.parse(MANIFEST).getroot().attrib
    release = json.loads((ROOT/'version.json').read_text())
    version = release['version']
    check(release['versionCode'] == int(meta[ANDROID+'versionCode']), 'Unexpected version code')
    if path == APP:
        check(hashlib.sha256(path.read_bytes()).hexdigest() == release.get('sha256'), 'Stale update digest')
    check(meta[ANDROID+'versionName'] == version, 'Manifest and editor versions differ')
    info = run(*tool('aapt'), 'dump', 'badging', path, capture=True)
    for key in ["name='com.mistfall.legaia.play'", "versionName='"+version+"'",
                "versionCode='"+meta[ANDROID+'versionCode']+"'", "application-label:'Mistfall'",
                "launchable-activity: name='com.mistfall.legaia.MainActivity'",
                "native-code: 'arm64-v8a'", "sdkVersion:'26'", "targetSdkVersion:'34'"]:
        check(key in info, 'Missing package metadata '+key)
    permissions = [line.split("'")[1] for line in info.splitlines() if line.startswith('uses-permission')]
    check(permissions == ['android.permission.INTERNET','android.permission.REQUEST_INSTALL_PACKAGES'], 'Unexpected permissions')
    with ZipFile(path) as package:
        # aapt may append the implicit API qualifier to drawable-nodpi.
        icon_paths = [f'res/drawable-nodpi{suffix}/{LAUNCHER.name}' for suffix in ('', '-v4')]
        icon = next((name for name in icon_paths if name in package.namelist()), None)
        adaptive = 'res/mipmap-anydpi-v26/mistfall.xml'
        check(icon and adaptive in package.namelist() and f"icon='{adaptive}'" in info, 'Unexpected Android launcher icon')
        check(LAUNCHER.read_bytes() == (ROOT/'art/orb.webp').read_bytes(), 'Expected Mistfall globe')
        check(package.read(icon) == LAUNCHER.read_bytes(), 'Launcher artwork mismatch')
        check(WORDMARK.read_bytes() == (ROOT/'art/wordmark.webp').read_bytes(), 'Expected Mistfall lettering')
        check(package.read(icon.replace(LAUNCHER.name,WORDMARK.name)) == WORDMARK.read_bytes(), 'Launcher lettering mismatch')
        layers = ET.parse(HERE/adaptive).findall('foreground/layer-list/item/inset')
        check(len(layers) == 2 and layers[0].get(ANDROID+'drawable') == '@drawable/mistfall_play'
              and layers[1].find('bitmap').get(ANDROID+'src') == '@drawable/mistfall_wordmark',
              'Expected Mistfall lettering over the globe')
        for lib in NATIVE:
            header = package.read(lib)[:20]
            check(header.startswith(b'\x7fELF\x02\x01') and header[18:20] == b'\xb7\x00', 'Expected ARM64 '+lib)
        notices = package.read('assets/ThirdParty.txt')
        for name in (b'OpenBIOS', b'SwanStation', b'GNU GENERAL PUBLIC LICENSE', b'libretro API', b'rcheevos'):
            check(name in notices, 'Incomplete third-party notices')
        check(package.testzip() is None, 'APK archive error')
        check(MATERIALS.stat().st_size == 1024*1024 and
              package.read('assets/rim-elm.luma') == MATERIALS.read_bytes(), 'Incorrect Rim Elm detail atlas')
        editor = package.read('assets/Mistfall.html')
        check(editor == EDITOR.read_bytes(), 'Editor mismatch')
        check(version.encode('utf-8') in editor, 'Stale Thor interface. Rebuild with python3 build.py.')
        check(package.read('classes.dex').startswith(b'dex\n'), 'Missing DEX program')
        check(package.getinfo('resources.arsc').compress_type == ZIP_STORED, 'Compressed resources')
        check(len(package.namelist()) == len(set(package.namelist())), 'Duplicate files')
        check(all(n in NATIVE or n in ('assets/ThirdParty.txt', 'AndroidManifest.xml', 'classes.dex', 'resources.arsc',
                        'assets/Mistfall.html', 'assets/rim-elm.luma', icon, adaptive)
                  or n == icon.replace(LAUNCHER.name,WORDMARK.name) or n.startswith('META-INF/') for n in package.namelist()), 'Unexpected file in APK')
    run(*tool('zipalign'), '-c', '4', path)
    report = run(*tool('apksigner'), 'verify', '--verbose', '--print-certs', path, capture=True)
    if official:
        check('Signer #1 certificate SHA-256 digest: '+RELEASE_CERT in report and
              'Number of signers: 1' in report, 'Expected the original Mistfall signing key')
    print(report.splitlines()[0], version, 'with matching app UI and launcher')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--sdk', default=os.getenv('ANDROID_HOME') or os.getenv('ANDROID_SDK_ROOT'))
    parser.add_argument('--ndk', type=Path, default=os.getenv('ANDROID_NDK_HOME'))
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

    run(sys.executable, ROOT/'build.py')
    if args.verify:
        verify(APP, tool)
        return
    if not args.keystore or not args.password_file:
        parser.error('Use --keystore and --password-file, with alias mistfall')
    key, password = args.keystore.resolve(), args.password_file.resolve()
    check(all(p.is_file() and ROOT not in p.parents for p in [key, password]),
          'Use existing private signing files outside the working tree')
    from native.build import build as build_native
    ndk = args.ndk or sdk/'ndk/27.3.13750724'
    run('node', 'test.cjs')
    run('node', 'card-test.cjs')
    run('node', 'starters.cjs')
    run('node', 'companion-test.cjs')
    run('node', 'combat-test.cjs')
    run('node', 'live-portrait-test.cjs')
    run('node', 'ledger-test.cjs')
    run('node', 'bestiary-test.cjs')
    run('node', 'interaction-test.cjs')
    out = HERE/'build/local.apk' if args.local else APP
    out.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=out.parent) as tmp:
        stage = Path(tmp)
        tests = stage/'unit-tests'
        tests.mkdir()
        assets, classes = stage/'assets', stage/'classes'
        assets.mkdir()
        classes.mkdir()
        build_native(ndk, HERE/'build/swan', stage)
        (assets/MATERIALS.name).write_bytes(MATERIALS.read_bytes())
        (assets/EDITOR.name).write_bytes(EDITOR.read_bytes())
        run('javac', '-parameters', '-source', '8', '-target', '8', '-encoding', 'UTF-8',
            '-bootclasspath', jar, '-d', classes, *sorted((HERE/'src').rglob('*.java')))
        run('javac', '-parameters', '-source', '8', '-target', '8', '-encoding', 'UTF-8', '-bootclasspath', jar,
            '-classpath', classes, '-d', tests, *sorted((HERE/'tests').glob('*.java')))
        run('node', HERE/'tests/companion-integration.cjs', os.pathsep.join(map(str,(tests,classes,jar,HERE))))
        for probe in ('LiveLinkProbe', 'MonsterModelTest', 'ArtPowerTest', 'PortraitSessionTest', 'IdleLoopTest', 'BattleLogTest', 'BattleRecorderTest', 'ManagedProfileTest', 'PlayerPadTest', 'StorageTest', 'PlaybackTest', 'TexturePackTest',
                      'AutoEnhanceTest', 'AutoLibraryTest', 'AutoSessionTest',
                      'TextureGalleryTest', 'RimElmTest', 'TextureReportTest', 'PlayUpdateTest', 'BatteryStatusTest',
                      'FrameTimingTest', 'CompanionDimTest', 'AdaptiveScaleTest'):
            run('java', '-cp', os.pathsep.join(map(str, (tests, classes, jar, HERE))), 'com.mistfall.legaia.'+probe)
        run(*tool('d8'), '--min-api', '26', '--lib', jar, '--output', stage,
            *sorted(classes.rglob('*.class')))
        raw, aligned, signed = stage/'raw.apk', stage/'aligned.apk', stage/'signed.apk'
        run(*tool('aapt'), 'package', '-f', '-I', jar, '-M', MANIFEST,
            '-S', HERE/'res', '-A', assets, '-F', raw)
        with ZipFile(raw, 'a', compression=ZIP_DEFLATED) as package:
            package.write(stage/'classes.dex', 'classes.dex')
            for lib in NATIVE:
                package.write(stage/lib, lib)
        run(*tool('zipalign'), '-f', '4', raw, aligned)
        run(*tool('apksigner'), 'sign', '--ks', key, '--ks-key-alias', 'mistfall',
            '--ks-pass', 'file:'+str(password), '--out', signed, aligned)
        verify(signed, tool, official=not args.local)
        signed.replace(out)
        if not args.local:
            release_file = ROOT/'version.json'
            release = json.loads(release_file.read_text())
            release['sha256'] = hashlib.sha256(out.read_bytes()).hexdigest()
            release_file.write_text(json.dumps(release, indent=2)+'\n', encoding='utf-8')
    print('Built', out)


if __name__ == '__main__':
    main()
