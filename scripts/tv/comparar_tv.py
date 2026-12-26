"""Gera uma comparação local a partir das rodadas do próprio coletor."""
from html import escape
from pathlib import Path
import argparse
import re

from medir_tv import resumo

CAMPOS = ('pacote', 'api', 'resolucao', 'segundos', 'origem')
METRICAS = {
    'p95_ms': ('Tempo de quadro · p95', 'ms'),
    'p99_ms': ('Tempo de quadro · p99', 'ms'),
    'atrasados_pct': ('Quadros atrasados', '%'),
    'pss_mib': ('Memória PSS', 'MiB'),
    'rss_mib': ('Memória RSS', 'MiB'),
}


def grupo(linhas, cenario):
    dados = [r for r in linhas if r['cenario'] == cenario]
    if not dados:
        raise ValueError(f'Sem rodadas válidas para {cenario}. Confira rodadas.csv.')
    por_metrica = {r['metrica']: r for r in dados}
    if len(dados) != len(por_metrica) or set(por_metrica) != set(METRICAS):
        raise ValueError(f'Use só uma versão e uma condição por cenário. Confira {cenario}.')
    return por_metrica


def numero(valor):
    if valor is None:
        return '—'
    return f'{valor:.2f}'.rstrip('0').rstrip('.').replace('.', ',').replace('-', '−')


def cartao(nome, unidade, a, b):
    escala = max(a['maximo'] or 0, b['maximo'] or 0, 1)

    def faixa(letra, dados):
        n = dados['rodadas_com_valor']
        if n == 0:
            return f'<p>{letra} · Sem leitura</p>'
        inicio, fim, centro = (dados[k] for k in ('minimo', 'maximo', 'mediana'))
        return f'''<div class="linha">
          <strong>{letra} · {numero(centro)} {unidade}</strong> <span>n = {n}</span>
          <div class="eixo" aria-hidden="true">
            <i style="left:{100*inicio/escala:.3f}%;width:{100*(fim-inicio)/escala:.3f}%"></i>
            <b style="left:{100*centro/escala:.3f}%"></b>
          </div>
          <small>{numero(inicio)} a {numero(fim)} {unidade} · MAD {numero(dados['mad'])}</small>
        </div>'''

    if min(a['rodadas_com_valor'], b['rodadas_com_valor']) < 5:
        delta, status = 'Faltam rodadas', 'São necessárias cinco leituras por versão.'
    else:
        diferenca = round(b['mediana'] - a['mediana'], 2)
        sinal = '+' if diferenca > 0 else ''
        delta = f"{sinal}{numero(diferenca)} {'p.p.' if unidade == '%' else unidade}"
        if b['maximo'] < a['minimo']:
            status = 'B ficou abaixo de A em todas as leituras.'
        elif b['minimo'] > a['maximo']:
            status = 'B ficou acima de A em todas as leituras.'
        else:
            status = 'As faixas se sobrepõem.'
    return f'''<article><h2>{nome}</h2><h3>{delta}</h3><p>{status}</p>
        {faixa('A', a)}{faixa('B', b)}</article>'''


def relatorio(linhas, original, revisao):
    if original == revisao:
        raise ValueError('Escolha dois cenários diferentes.')
    a, b = grupo(linhas, original), grupo(linhas, revisao)
    primeira, segunda = a['p95_ms'], b['p95_ms']
    for campo in CAMPOS:
        if not primeira.get(campo) or primeira[campo] != segunda.get(campo):
            raise ValueError(f'Rodadas incompatíveis ou sem informação de {campo}.')
    hashes = [r.get('apk_sha256') for r in (primeira, segunda)]
    verificacao = 'Os arquivos instalados não foram conferidos. Para verificar os dois, use --apk em cada coleta.'
    if any(hashes):
        if not all(isinstance(h, str) and re.fullmatch('[0-9a-f]{64}', h) for h in hashes):
            raise ValueError('Confira os dois APKs com --apk ou separe as medições sem conferência.')
        if hashes[0] == hashes[1]:
            raise ValueError('A e B usaram o mesmo arquivo. Confira a instalação de cada APK.')
        verificacao = f'APKs conferidos · início do SHA-256 · A {hashes[0][:12]} · B {hashes[1][:12]}'
    condicao = ' · '.join(escape(str(primeira[k])) for k in CAMPOS[1:])
    cards = ''.join(cartao(titulo, unidade, a[k], b[k]) for k, (titulo, unidade) in METRICAS.items())
    return f'''<!doctype html><html lang="pt-BR"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Comparação de TV · Kiri Launcher</title>
<style>
*{{box-sizing:border-box}}body{{margin:0 auto;padding:24px;max-width:960px;background:#f2f6f5;
color:#122d34;font:16px/1.45 system-ui,sans-serif;overflow-wrap:anywhere}}h1,h2,h3,p{{margin:0 0 10px}}
main{{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,370px),1fr));gap:16px;margin:24px 0}}
article{{background:white;padding:24px;border:1px solid #d8e3e1;border-radius:20px;break-inside:avoid}}
h2{{font-size:17px}}h3{{font-size:28px}}span,small,p{{color:#415961}}small{{font-size:14px}}
.linha{{margin-top:18px;color:#494c9c}}.linha:last-child{{color:#00675e}}span{{float:right}}
.eixo{{margin:12px 5px;position:relative;height:6px;border-radius:4px;background:#e3ebeb}}
i,b{{display:block;position:absolute}}i{{background:currentColor;height:6px;border-radius:4px}}
b{{width:4px;height:16px;top:-5px;margin-left:-2px;background:currentColor;box-shadow:0 0 0 2px white}}
@media print{{*{{print-color-adjust:exact}}}}
</style><body><header><p>KIRI LAUNCHER · ANDROID TV</p><h1>Comparação de duas versões</h1>
<p>A · {escape(original)} · {escape(str(primeira['versao']))}<br>
B · {escape(revisao)} · {escape(str(segunda['versao']))}</p>
<p>{verificacao}</p>
<p>API · Resolução · Segundos · Origem<br>{condicao}</p></header>
<p>O destaque mostra a mediana de B menos a de A. Uma queda indica um valor menor em B.
Nos atrasos, a diferença é em pontos percentuais. Cada gráfico parte de zero e usa a mesma escala para A e B.</p>
<main>{cards}</main>
<p>A faixa vai do mínimo ao máximo e o traço marca a mediana. MAD é o desvio absoluto mediano entre rodadas.
O p95 e o p99 são medianas dos percentis fornecidos pelo Android. A memória foi lida no fim de cada rodada.</p>
<p>As faixas descrevem estas amostras. Confirme a mesma TV, frequência, catálogo, fundo e sequência de comandos.
Confira também a nitidez, o foco e a volta à tela inicial antes de concluir se houve melhora.</p></body></html>'''


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('original')
    parser.add_argument('revisao')
    parser.add_argument('--saida', type=Path, default=Path('medicoes-kiri'))
    args = parser.parse_args()
    try:
        html = relatorio(resumo(args.saida), args.original, args.revisao)
    except ValueError as erro:
        parser.error(str(erro))
    caminho = args.saida / 'comparacao.html'
    caminho.write_text(html, encoding='utf-8')
    print(caminho)


if __name__ == '__main__':
    main()
