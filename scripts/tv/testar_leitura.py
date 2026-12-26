"""Testes do leitor com saídas sintéticas dos formatos Android 11 e 16."""
import contextlib, csv, io, json, tempfile, unittest
from pathlib import Path
from medir_tv import metricas, resumo, variacao

class Formatos(unittest.TestCase):
    def test_do_android_11(self):
        saida = """Total frames rendered: 320
Janky frames: 16 (5.00%)
50th percentile: 7ms
90th percentile: 21ms
95th percentile: 26ms
99th percentile: 34ms"""
        d = metricas(saida, '    TOTAL   65536  30214  23940  20567')
        self.assertEqual(d['atrasados_pct'],5)
        self.assertEqual(d['p95_ms'],26)
        self.assertEqual(d['pss_mib'],64)
        self.assertFalse(d['amostra_curta'])

    def test_formato_atual(self):
        resultado = """Total frames rendered: 200
Janky frames: 16 (8.00%)
Janky frames (legacy): 30 (15.00%)
95th percentile: 20ms"""
        d = metricas(resultado, '   TOTAL PSS:   102400  TOTAL RSS:   153600  TOTAL SWAP PSS: 0')
        self.assertEqual((d['atrasados'],d['pss_mib'],d['rss_mib']), (16,100,150))

    def test_ausencia_e_zero(self):
        for saida in ['', 'Total frames rendered: 0\nJanky frames: 0 (0.00%)']:
            d = metricas(saida, '')
            self.assertIsNone(d['atrasados_pct'])
            self.assertIsNone(d['p95_ms'])
            self.assertIsNone(d['pss_mib'])
            self.assertTrue(d['amostra_curta'])

    def test_mediana_ignora_amostra_curta(self):
        with tempfile.TemporaryDirectory() as t:
            raiz = Path(t)
            for i,p95 in enumerate([20,30,40,999]):
                pasta=raiz / str(i)
                pasta.mkdir()
                d = metricas(f"Total frames rendered: {4 if i==3 else 200}\nJanky frames: 2\n95th percentile: {p95}ms", '')
                d.update(cenario="simulado",versao="x",api="35",resolucao="teste",segundos=30)
                (pasta / 'resultado.json').write_text(json.dumps(d))
            with contextlib.redirect_stdout(io.StringIO()):
                resumo(raiz)
            texto = (raiz / 'medianas.csv').read_text(encoding='utf-8-sig')
            self.assertIn(';3;30;',texto)


    def test_dispersao_por_metrica(self):
        self.assertEqual(variacao([9, 10, 10, 11, 100]), dict(
            rodadas_com_valor=5, mediana=10, mad=1, minimo=9, maximo=100,
        ))
        self.assertEqual(variacao([8, 11])['mad'], 1.5)
        self.assertIsNone(variacao([9])['mad'])
        self.assertIsNone(variacao([])['mediana'])

    def test_variacao_separa_origens_e_valores_ausentes(self):
        with tempfile.TemporaryDirectory() as t:
            raiz = Path(t)
            for i, origem in enumerate(('atividade', 'atividade', 'processo')):
                pasta = raiz / str(i)
                pasta.mkdir()
                d = metricas('Total frames rendered: 200\nJanky frames: 8\n95th percentile: 32ms', '')
                d.update(cenario='teste', origem=origem, pss_mib=64 if i == 1 else None)
                (pasta / 'resultado.json').write_text(json.dumps(d))
            with contextlib.redirect_stdout(io.StringIO()):
                resumo(raiz)
            with (raiz / 'variacao.csv').open(encoding='utf-8-sig') as f:
                rows = {(r['origem'], r['metrica']): r for r in csv.DictReader(f, delimiter=';')}
            self.assertEqual(rows['atividade', 'p95_ms']['rodadas_com_valor'], '2')
            self.assertEqual(rows['atividade', 'pss_mib']['rodadas_com_valor'], '1')
            self.assertEqual(rows['atividade', 'pss_mib']['mad'], '')
            self.assertEqual(rows['processo', 'pss_mib']['rodadas_com_valor'], '0')
            self.assertEqual(rows['processo', 'pss_mib']['mediana'], '')

    def test_processo_nao_inflaciona_janela(self):
        gfx = """Total frames rendered: 900
Janky frames: 2
95th percentile: 50ms
Window: io.github.johankrs.kiri.debug/io.github.johankrs.kiri.MainActivity
Total frames rendered: 7
Janky frames: 1
95th percentile: 16ms
Window: outra/Atividade
Total frames rendered: 800
Janky frames: 40
95th percentile: 100ms"""
        d=metricas(gfx,'TOTAL PSS: 10240     TOTAL RSS: 35840')
        self.assertEqual((d['origem'],d['quadros'],d['p95_ms'],d['quadros_processo'],d['p95_processo_ms']),
                          ('atividade',7,16,900,50))
        self.assertTrue(d['amostra_curta'])
        self.assertEqual(d['atrasados_pct'],14.29)
        self.assertEqual((d['pss_mib'],d['rss_mib']),(10,35))

    def test_janela_sem_quadro_nao_herda_percentil_do_processo(self):
        gfx = """Total frames rendered: 600
Janky frames: 1
95th percentile: 9ms
Window: io.github.johankrs.kiri/.MainActivity
Total frames rendered: 0
Janky frames: 0"""
        d=metricas(gfx,'')
        self.assertEqual((d['origem'],d['quadros'],d['p95_ms']),('atividade',0,None))

    def test_so_processo_se_janela_sem_contadores(self):
        gfx = """Total frames rendered: 400
Janky frames: 6
95th percentile: 12ms
Window: io.github.johankrs.kiri/.MainActivity
---PROFILEDATA---"""
        d=metricas(gfx,'')
        self.assertEqual((d['origem'],d['quadros'],d['p95_ms']),('processo',400,12))

if __name__ == '__main__':
    unittest.main()
