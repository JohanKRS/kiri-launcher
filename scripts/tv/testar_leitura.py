"""Testes do leitor com saídas sintéticas dos formatos Android 11 e 16."""
import contextlib, csv, io, json, tempfile, unittest
from pathlib import Path
from medir_tv import metricas, resumo, variacao

class Arquivos(unittest.TestCase):
    pacote = 'io.github.johankrs.kiri.debug'
    instalado = f'/data/app/~~tEsTe-1==/{pacote}-cC0h_1==/base.apk'

    def test_confere_so_o_apk_da_versao_em_teste(self):
        from medir_tv import conferir_apk
        from hashlib import sha256
        from unittest.mock import Mock, call
        with tempfile.TemporaryDirectory() as t:
            apk = Path(t) / 'A com espaço.apk'
            apk.write_bytes(b'Kiri' * 180000)
            esperado = sha256(apk.read_bytes()).hexdigest()
            shell = Mock(side_effect=[f'package:{self.instalado}\n', f'{esperado}  {self.instalado}\n'])
            self.assertEqual(conferir_apk(shell, self.pacote, apk), (esperado, self.instalado))
            self.assertEqual(shell.call_args_list, [
                call('pm', 'path', self.pacote), call('sha256sum', self.instalado),
            ])

    def test_nao_inicia_com_o_outro_apk_ou_sem_conseguir_ler(self):
        from medir_tv import conferir_apk
        from unittest.mock import Mock
        with tempfile.TemporaryDirectory() as t:
            apk = Path(t) / 'B.apk'
            apk.write_bytes(b'B')
            for resultado in ('a' * 64 + '  base.apk', 'Permission denied', ''):
                shell = Mock(side_effect=['package:' + self.instalado, resultado])
                with self.subTest(resultado=resultado), self.assertRaises(SystemExit):
                    conferir_apk(shell, self.pacote, apk)
            with self.assertRaises(SystemExit):
                conferir_apk(Mock(), self.pacote, Path(t) / 'ausente.apk')

    def test_recusa_pacotes_divididos_e_nao_repassa_texto_livre_ao_shell(self):
        from medir_tv import caminho_instalado
        from unittest.mock import Mock
        for saida in ('', 'package:/data/app/abc;echo/foo/base.apk',
                      'package:' + self.instalado + '\npackage:/data/app/abc/split.apk'):
            shell = Mock(return_value=saida)
            with self.subTest(saida=saida), self.assertRaises(SystemExit):
                caminho_instalado(shell, self.pacote)
            shell.assert_called_once_with('pm', 'path', self.pacote)


    def test_registra_so_o_resumo_e_descarta_troca_durante_a_medicao(self):
        from argparse import Namespace
        from hashlib import sha256
        from subprocess import CompletedProcess
        from unittest.mock import patch
        from medir_tv import coleta
        conteudo = b'Kiri B'
        digest = sha256(conteudo).hexdigest()
        caminho_novo = self.instalado.replace('tEsTe-1', 'tEsTe-2')

        def resposta(cmd, **kwargs):
            partes = cmd[cmd.index('shell') + 1:]
            if partes[:2] == ['pm', 'path']:
                texto = 'package:' + next(caminhos)
            elif partes == ['sha256sum', self.instalado]:
                texto = digest + '  ' + self.instalado
            elif partes == ['dumpsys', 'activity', 'activities']:
                texto = f'topResumedActivity=ActivityRecord{{a u0 {self.pacote}/.MainActivity}}'
            elif partes[0] == 'getprop':
                texto = '33'
            elif partes == ['wm', 'size']:
                texto = 'Physical size: 1280x720'
            elif partes[:2] == ['dumpsys', 'package']:
                texto = 'versionName=0.8.0'
            elif 'gfxinfo' in partes:
                texto = 'Total frames rendered: 320\nJanky frames: 16\n95th percentile: 20ms'
            elif 'meminfo' in partes:
                texto = 'TOTAL PSS: 65536'
            else:
                self.fail(cmd)
            return CompletedProcess(cmd, 0, texto, '')

        with tempfile.TemporaryDirectory() as t, contextlib.redirect_stdout(io.StringIO()), \
                patch('medir_tv.subprocess.run', side_effect=resposta), patch('medir_tv.time.sleep'):
            raiz = Path(t)
            apk = raiz / 'B.apk'
            apk.write_bytes(conteudo)
            args = Namespace(serial='meu_serial', pacote=self.pacote, apk=apk, direto=True,
                             segundos=30, saida=raiz, cenario='B-grade')
            caminhos = iter([self.instalado, caminho_novo])
            with self.assertRaisesRegex(SystemExit, 'reinstalado'):
                coleta(args)
            self.assertFalse(list(raiz.glob('*/resultado.json')))
            caminhos = iter([self.instalado, self.instalado])
            coleta(args)
            resultado, = raiz.glob('*/resultado.json')
            texto = resultado.read_text(encoding='utf-8')
            self.assertEqual(json.loads(texto)['apk_sha256'], digest)
            for valor in (self.instalado, str(raiz), 'meu_serial'):
                self.assertNotIn(valor, texto)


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

class Comparacao(unittest.TestCase):
    def grupos(self, **outros):
        grupos = []
        for nome, valores in (('A', [15, 16, 17, 16, 18]), ('B', [13, 11, 10, 12, 14])):
            for medida in ('p95_ms', 'p99_ms', 'atrasados_pct', 'pss_mib', 'rss_mib'):
                dados = dict(cenario=nome, versao='0.8.0', metrica=medida, api='33', resolucao='1280x720',
                             pacote='debug', segundos=30, origem='atividade', **variacao(valores))
                if nome == 'B':
                    dados.update(outros)
                grupos.append(dados)
        return grupos

    def test_compara_mediana_e_faixas_sem_misturar_as_unidades(self):
        from comparar_tv import relatorio
        html = relatorio(self.grupos(versao='0.8.1'), 'A', 'B')
        for valor in ('−4 ms', '−4 p.p.', '−4 MiB', 'B ficou abaixo de A', '0.8.0', '0.8.1'):
            self.assertIn(valor, html)
        self.assertNotIn('https://', html)

    def test_nao_confunde_faixas_sobrepostas_com_reducao_consistente(self):
        from comparar_tv import relatorio
        html = relatorio(self.grupos(maximo=16), 'A', 'B')
        self.assertIn('As faixas se sobrepõem', html)
        self.assertNotIn('B ficou abaixo de A', html)
        html = relatorio(self.grupos(**variacao([20, 21, 20, 22, 20])), 'A', 'B')
        self.assertIn('B ficou acima de A', html)

    def test_exige_cinco_amostras_por_metrica(self):
        from comparar_tv import relatorio
        grupos = self.grupos()
        grupos[-1].update(variacao([10]))
        grupos[-2].update(variacao([]))
        html = relatorio(grupos, 'A', 'B')
        self.assertEqual(html.count('Faltam rodadas'), 2)
        self.assertNotIn('−4 MiB', html)
        self.assertIn('−4 ms', html)

    def test_recusa_condicoes_diferentes_e_grupos_ambiguos(self):
        from comparar_tv import relatorio
        for k in ('origem', 'resolucao', 'api', 'segundos', 'pacote'):
            with self.subTest(k=k), self.assertRaises(ValueError):
                relatorio(self.grupos(**{k: 'outra'}), 'A', 'B')
        for a, b in (('A', 'A'), ('X', 'B'), ('A', 'C')):
            with self.assertRaises(ValueError):
                relatorio(self.grupos(), a, b)
        with self.assertRaises(ValueError):
            relatorio(self.grupos() + self.grupos(versao='0.8.1'), 'A', 'B')

    def test_relatorio_usa_apenas_rodadas_aceitas_pelo_resumo(self):
        from comparar_tv import relatorio
        with tempfile.TemporaryDirectory() as t:
            raiz = Path(t)
            for cenario, p95 in [('antiga', 20), ('nova', 13)]:
                for i in range(6):
                    pasta = raiz / f'{cenario}-{i}'
                    pasta.mkdir()
                    tempos = f'Total frames rendered: {87 if i == 0 else 120}\nJanky frames: 2\n'
                    dados = metricas(tempos + f'95th percentile: {900 if i == 0 else p95}ms', '')
                    dados.update(cenario=cenario, versao='0.8.0', api='33', resolucao='1280x720',
                                 pacote='debug', segundos=30)
                    (pasta / 'resultado.json').write_text(json.dumps(dados))
            with contextlib.redirect_stdout(io.StringIO()):
                linhas = resumo(raiz)
            html = relatorio(linhas, 'antiga', 'nova')
            self.assertIn('−7 ms', html)
            self.assertIn('n = 5', html)
            self.assertNotIn('900 ms', html)
            self.assertEqual(html.count('Faltam rodadas'), 3)

    def test_separa_apks_do_mesmo_numero_e_indica_conferencia(self):
        from comparar_tv import relatorio
        dados = self.grupos()
        for linha in dados:
            linha['apk_sha256'] = linha['cenario'].lower() * 64
        html = relatorio(dados, 'A', 'B')
        for chave in ('a' * 12, 'b' * 12, 'SHA-256'):
            self.assertIn(chave, html)
        for invalido in ('a' * 64, None, 'incompleto'):
            grupo = [dict(r, apk_sha256=invalido) if r['cenario'] == 'B' else r for r in dados]
            with self.subTest(valor=invalido), self.assertRaises(ValueError):
                relatorio(grupo, 'A', 'B')

    def test_nao_agrupa_builds_diferentes_mesmo_com_a_mesma_versao_e_cenario(self):
        with tempfile.TemporaryDirectory() as t:
            raiz = Path(t)
            for digest in ['a' * 64, 'b' * 64, None]:
                pasta = raiz / str(digest)
                pasta.mkdir()
                d = metricas('Total frames rendered: 150\nJanky frames: 8\n95th percentile: 20ms', '')
                d.update(cenario='original', versao='0.8.0', apk_sha256=digest)
                (pasta / 'resultado.json').write_text(json.dumps(d))
            with contextlib.redirect_stdout(io.StringIO()):
                linhas = resumo(raiz)
            self.assertEqual(len(linhas), 15)
            self.assertEqual({r['apk_sha256'] for r in linhas}, {'a' * 64, 'b' * 64, None})

    def test_comparacao_escapa_os_dados_do_aparelho(self):
        from comparar_tv import relatorio
        html = relatorio(self.grupos(versao='<b>local</b>'), 'A', 'B')
        self.assertNotIn('<b>local</b>', html)
        self.assertIn('&lt;b&gt;local&lt;/b&gt;', html)

if __name__ == '__main__':
    unittest.main()
