#!/usr/bin/env python3
# USB-only companion for the user's SUNMI V2s and Mac. No listening ports.
import os, pathlib, shutil, subprocess, sys, re, time
base=pathlib.Path(__file__).resolve().parent
sdk=shutil.which('adb') or str(pathlib.Path.home()/'Library/Android/sdk/platform-tools/adb')
if not pathlib.Path(sdk).is_file():
    sys.exit('未找到 adb。请先安装 Android SDK Platform-Tools，或把 adb 所在目录加入 PATH。')
binary=base/'MacLift'
if not binary.is_file():
    subprocess.run(['xcrun','swiftc',str(base/'Lift.swift'),'-o',str(binary)],check=True)
app_id='studio.shici.dev' if '--dev' in sys.argv else 'studio.shici'
remote='/sdcard/Android/data/'+app_id+'/files/cutout'
print('目标应用：'+app_id,flush=True)
def adb(*args,buf=None,limit=7):
    return subprocess.run([str(sdk),'-d',*args],input=buf,stdout=subprocess.PIPE,stderr=subprocess.PIPE,timeout=limit,check=True).stdout
def main():
    if b'V2s' not in adb('shell','getprop ro.product.model'):
        print('请只连接一台已开启 USB 调试的商米 V2s。');return
    print('已连接 V2s。请在「单词 +1」中拍照，点「选主体 → 用 Mac 抠图」。')
    print('只有点击该按钮时，才会通过 USB 传输当前照片。没有网络上传。')
    print('按 Control+C 结束。闲置 15 分钟后会自动关闭。',flush=True)
    seen=set()
    until=time.monotonic()+900
    while time.monotonic()<until:
        names=adb('shell','if [ -d '+remote+' ]; then ls -1 '+remote+'; fi').decode().splitlines()
        for name in names:
            if not re.fullmatch(r'[0-9a-f-]{36}\.jpg',name) or name in seen: continue
            src=remote+'/'+name
            seen.add(name)
            img=adb('exec-out','cat '+src)
            if len(img)>4000000 or not img.startswith(b'\xff\xd8'):continue
            print('收到请求，正在调用 Apple Vision…',flush=True)
            try:
                result=subprocess.run([str(binary)],input=img,stdout=subprocess.PIPE,timeout=12)
                alpha=result.stdout if result.returncode==0 else b'!'
            except subprocess.TimeoutExpired:alpha=b'!'
            del img
            adb('shell','-T','cat > '+src+'.part && if [ -f '+src+' ]; then mv '+src+'.part '+src+'.mask; fi',buf=alpha)
            print('已送回轮廓。' if len(alpha)>1 else '未发现清晰的前景。',flush=True)
            until=time.monotonic()+900
            if '--once' in sys.argv:return
        time.sleep(.55)
try:main()
except KeyboardInterrupt:print('已关闭。')
except (OSError,subprocess.SubprocessError):
    print('未能连接。请检查 USB 数据线、Android 平台工具和 V2s 上的调试授权，再重新打开。')
    sys.exit(1)
