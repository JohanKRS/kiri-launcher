#!/usr/bin/env python3
"""Mede uma TV com adb. Usa só o pacote do Kiri e não grava identificadores ou o logcat."""
import argparse, csv, datetime, hashlib, json, re, statistics, subprocess, time
from pathlib import Path

PACOTES = ('io.github.johankrs.kiri.debug', 'io.github.johankrs.kiri')
GRUPO = ['cenario','versao','api','resolucao','segundos','origem','pacote','apk_sha256']
CAMPOS = GRUPO + ['quadros','atrasados','atrasados_pct',
          'p50_ms','p90_ms','p95_ms','p99_ms','pss_mib','rss_mib','amostra_curta','quadros_processo','p95_processo_ms']

def campo(padrao, texto):
    achado = re.search(padrao, texto, re.M | re.I)
    return achado.group(1) if achado else None

def inteiro(padrao, texto):
    n = campo(padrao, texto)
    return int(n) if n is not None else None

def mib(valor):
    return round(valor / 1024, 2) if valor is not None else None

def blocos(gfx):
    """Preferir a janela da atividade quando o Android também conta superfícies separadas."""
    partes = re.split(r'(?im)^[ \t]*Window:[ \t]*', gfx)
    processo = partes[0]
    for janela in partes[1:]:
        titulo = janela.split('\n',1)[0]
        if re.search(r'io\.github\.johankrs\.kiri(?:\.debug)?/(?:io\.github\.johankrs\.kiri)?\.MainActivity\b', titulo):
            if 'Total frames rendered:' in janela:
                return processo, 'atividade', janela
    return processo, 'processo', processo

def metricas(gfx, memoria):
    processo, origem, gfx = blocos(gfx)
    quadros = inteiro(r'^\s*Total frames rendered:\s*(\d+)', gfx)
    atrasados = inteiro(r'^\s*Janky frames:\s*(\d+)', gfx)
    total = inteiro(r'\bTOTAL PSS:\s*(\d+)', memoria)
    if total is None:
        total = inteiro(r'^\s*TOTAL\s+(\d+)', memoria)
    d = dict(origem=origem, quadros=quadros, atrasados=atrasados,
             quadros_processo=inteiro(r'^\s*Total frames rendered:\s*(\d+)',processo),
             p95_processo_ms=inteiro(r'^\s*95th percentile:\s*(\d+)ms',processo),
             atrasados_pct=round(100*atrasados/quadros, 2) if quadros and atrasados is not None else None,
             pss_mib=mib(total),rss_mib=mib(inteiro(r'\bTOTAL RSS:\s*(\d+)', memoria)),
             amostra_curta=not quadros or quadros < 100)
    for q in (50,90,95,99):
        d[f'p{q}_ms'] = inteiro(r'^\s*'+str(q)+r'th percentile:\s*(\d+)ms',gfx)
    return d

MEDIDAS = ('p95_ms', 'p99_ms', 'atrasados_pct', 'pss_mib', 'rss_mib')


def variacao(valores):
    """Dispersão entre rodadas. Cada rodada tem o mesmo peso."""
    if not valores:
        return dict(rodadas_com_valor=0, mediana=None, mad=None, minimo=None, maximo=None)
    centro = statistics.median(valores)
    desvio = statistics.median(abs(x - centro) for x in valores)
    return dict(
        rodadas_com_valor=len(valores), mediana=round(centro, 2),
        mad=round(desvio, 2) if len(valores) > 1 else None,
        minimo=min(valores), maximo=max(valores),
    )


def resumo(raiz):
    corridas = [json.loads(arq.read_text(encoding='utf8')) for arq in sorted(raiz.glob('*/resultado.json'))]
    if not corridas:
        raise SystemExit('Nenhuma rodada encontrada na pasta.')
    def csv_gravar(nome, linhas, colunas):
        with (raiz / nome).open('w',encoding='utf-8-sig',newline='') as f:
            w = csv.DictWriter(f, fieldnames=colunas, delimiter=';')
            w.writeheader()
            w.writerows(linhas)
    csv_gravar('rodadas.csv', [{k:r.get(k) for k in CAMPOS} for r in corridas], CAMPOS)
    grupos = {}
    for r in corridas:
        chave = tuple(r.get(c) for c in GRUPO)
        if not r['amostra_curta'] and r['p95_ms'] is not None and r['atrasados_pct'] is not None:
            grupos.setdefault(chave, []).append(r)
    saida = []
    dispersao = []
    for chave, linhas in grupos.items():
        grupo = dict(zip(GRUPO, chave))
        row = dict(grupo, rodadas_validas=len(linhas))
        for k in MEDIDAS:
            valores = [r[k] for r in linhas if r.get(k) is not None]
            amostra = variacao(valores)
            row['mediana_' + k] = amostra['mediana']
            dispersao.append(dict(grupo, metrica=k, **amostra))
        saida.append(row)
        print(row)
    csv_gravar('medianas.csv', saida, GRUPO + ['rodadas_validas'] + ['mediana_' + k for k in MEDIDAS])
    csv_gravar('variacao.csv', dispersao, GRUPO + ['metrica', *variacao([])])
    print('Rodadas:',len(corridas),'| Com menos de 100 quadros ou sem percentis/taxa suficientes:',
          len(corridas) - sum(map(len,grupos.values())))
    return dispersao

def caminho_instalado(shell, pacote):
    """O kit usa APK único. Não aceite splits nem repasse texto livre do dispositivo ao shell."""
    saida = shell('pm', 'path', pacote).strip()
    caminho = re.fullmatch(r'package:(/data/app/(?:[A-Za-z0-9_~+=.-]+/)+base\.apk)', saida)
    if not caminho or '..' in caminho[1].split('/'):
        raise SystemExit('Para conferir --apk, instale um APK único do kit no dispositivo de teste.')
    return caminho[1]


def conferir_apk(shell, pacote, arquivo):
    """Verifique A ou B antes de zerar os contadores. Os dois podem ter o mesmo versionName."""
    resumo_local = hashlib.sha256()
    try:
        with arquivo.open('rb') as f:
            for bloco in iter(lambda: f.read(256 * 1024), b''):
                resumo_local.update(bloco)
    except OSError:
        raise SystemExit('Não foi possível abrir o arquivo local informado em --apk.')
    caminho = caminho_instalado(shell, pacote)
    instalado = shell('sha256sum', caminho).split()
    if not instalado or not re.fullmatch('[a-f0-9]{64}', instalado[0]):
        raise SystemExit('Não foi possível conferir o APK instalado pelo ADB. Nada foi medido.')
    if resumo_local.hexdigest() != instalado[0]:
        raise SystemExit('O APK da TV difere de --apk. Confira a instalação e o cenário. Nada foi medido.')
    return instalado[0], caminho


def coleta(args):
    prefixo = ['adb'] + (['-s', args.serial] if args.serial else [])
    def shell(*partes):
        try:
            r = subprocess.run([*prefixo,'shell',*partes],capture_output=True,text=True,
                               encoding='utf8',errors='replace',timeout=150,check=True)
            return r.stdout
        except FileNotFoundError:
            raise SystemExit('Instale Android SDK Platform Tools e deixe adb no PATH.')
        except (subprocess.CalledProcessError,subprocess.TimeoutExpired):
            raise SystemExit('O ADB não respondeu. Verifique adb devices, a autorização e --serial.')
    def em_foco():
        atividades = shell('dumpsys','activity','activities')
        return any(re.search(r'(?<![\w.])'+re.escape(args.pacote)+r'/',linha)
                   for linha in atividades.splitlines() if 'ResumedActivity' in linha or 'topResumedActivity' in linha)
    if not em_foco():
        raise SystemExit('Abra a tela do Kiri no aparelho e confirme o pacote. Nada foi medido.')
    api = shell('getprop','ro.build.version.sdk').strip()
    resolucao = (shell('wm','size').strip().splitlines() or ['indisponível'])[-1]
    ver = campo(r'\bversionName=([^\s]+)',shell('dumpsys','package',args.pacote)) or 'indisponível'
    digest, instalado = None, None
    if args.apk:
        digest, instalado = conferir_apk(shell, args.pacote, args.apk)
        print('APK conferido · SHA-256', digest)
    if not args.direto:
        input('Prepare a tela indicada no cenário. Pressione Enter para começar. ')
    if not em_foco():
        raise SystemExit('O Kiri saiu de primeiro plano. Repita a rodada.')
    zerar = shell('dumpsys','-t','45','gfxinfo',args.pacote,'reset')
    if re.search('timeout|no process|not found|permission denial', zerar, re.I):
        raise SystemExit('Não foi possível zerar os contadores do processo.')
    print('Pode usar o controle agora, por',args.segundos,'segundos.',flush=True)
    time.sleep(args.segundos)
    print('Pare o movimento. Lendo os contadores...',flush=True)
    gfx = shell('dumpsys','-t','45','gfxinfo',args.pacote,'framestats')
    memoria = shell('dumpsys','-t','45','meminfo','--local','-s',args.pacote)
    if metricas(gfx,memoria)['pss_mib'] is None:
        memoria = shell('dumpsys','-t','45','meminfo',args.pacote)
    if not em_foco():
        raise SystemExit('O Kiri saiu de primeiro plano. Repita a rodada.')
    if instalado and caminho_instalado(shell, args.pacote) != instalado:
        raise SystemExit('O pacote foi reinstalado durante a rodada. Repita a medição.')
    r = dict(cenario=args.cenario,pacote=args.pacote,versao=ver,api=api,resolucao=resolucao,segundos=args.segundos,
             apk_sha256=digest,
             **metricas(gfx,memoria))
    pasta = args.saida / (datetime.datetime.now().strftime('%Y%m%d-%H%M%S-%f')+'-'+args.cenario)
    pasta.mkdir(parents=True,exist_ok=False)
    (pasta/'resultado.json').write_text(json.dumps(r,indent=2,ensure_ascii=False)+'\n',encoding='utf8')
    # Só guardamos os totais de memória e as estatísticas de quadro. Nenhuma lista de janelas.
    _, origem, escolhido = blocos(gfx)
    linhas = ['Contadores de '+origem]+[l.strip() for l in escolhido.splitlines() if re.match(
        r'^\s*(?:Total frames rendered|Janky frames|\d+th percentile|Number (?:Missed|High|Slow|Frame))',l)]
    (pasta/'quadros.txt').write_text('\n'.join(linhas)+'\n',encoding='utf8')
    print(json.dumps(r,indent=2,ensure_ascii=False),pasta)
    if origem == 'processo':
        print('Só há contadores do processo. Eles podem incluir superfícies de fundo. Separe por origem.')
    if r['pss_mib'] is None:
        print('Este aparelho não informou a memória PSS.')
    if r['amostra_curta']:
        print('Amostra curta. Repita com mais movimento ou duração para comparar o p95.')
    if r['p95_ms'] is None or r['atrasados_pct'] is None:
        print('Este sistema não fornece todos os contadores esperados. Use Perfetto ou FrameTimeline.')

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('-s','--serial',help='aparelho de teste mostrado em adb devices')
    p.add_argument('--pacote',choices=PACOTES,default=PACOTES[0])
    p.add_argument('--apk',type=Path,help='confirmar que o arquivo local coincide com o APK único instalado')
    p.add_argument('--cenario',default='base-todos',help='use rótulos diferentes para base e proposta')
    p.add_argument('--segundos',type=int,default=30)
    p.add_argument('--saida',type=Path,default=Path('medicoes-kiri'))
    p.add_argument('--direto',action='store_true',help='não aguardar Enter')
    p.add_argument('--resumir',action='store_true',help='ler rodadas locais e gerar CSV, sem acessar ADB')
    a=p.parse_args()
    if not re.fullmatch(r'[a-zA-Z0-9_-]{1,64}',a.cenario) or not 3 <= a.segundos <= 300:
        p.error('Use rótulos simples e uma duração de 3 a 300 segundos.')
    return resumo(a.saida) if a.resumir else coleta(a)

if __name__ == '__main__':
    main()
