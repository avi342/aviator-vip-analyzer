using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Windows.Forms;
using System.Diagnostics;
using System.Globalization;
using System.Text.RegularExpressions;
using System.Collections.Generic;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Threading;

namespace Robo1Capture
{
    static class Program
    {
        [STAThread]
        static void Main()
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new MainForm());
        }
    }

    public class MainForm : Form
    {
        private Rectangle[] regions = new Rectangle[2];
        private Label[] labels = new Label[2];
        private Button[] selectButtons = new Button[2];
        private System.Windows.Forms.Timer timer;
        private string outputDir = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "capturas");
        private Label status;
        private string ocrDir = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "ocr");
        private string[] lastSavedValue = new string[2];
        private string[] pendingValue = new string[2];
        private int[] pendingCount = new int[2];
        private bool[] roundRegistered = new bool[2];
        private string[] pendingRoundValue = new string[2];
        private int[] pendingRoundCount = new int[2];
        private List<string>[] liveValues = new List<string>[] { new List<string>(), new List<string>() };
        private List<long>[] liveTimes = new List<long>[] { new List<long>(), new List<long>() };
        private TcpListener apiListener;
        private Thread apiThread;
        private volatile bool apiRunning;

        private class OcrWord
        {
            public string Text;
            public int Top;
            public int Left;
            public int Bottom;
        }

        private class RoundRead
        {
            public bool EndMarkerFound;
            public string Multiplier;
        }

        public MainForm()
        {
            Text = "Captura dos gráficos - Robô 1";
            Width = 440; Height = 230;
            FormBorderStyle = FormBorderStyle.FixedDialog;
            MaximizeBox = false;
            StartPosition = FormStartPosition.CenterScreen;
            for (int i = 0; i < 2; i++)
            {
                int n = i;
                selectButtons[i] = new Button();
                selectButtons[i].Text = "Selecionar área do gráfico " + (i + 1);
                selectButtons[i].Left = 15; selectButtons[i].Top = 15 + i * 48;
                selectButtons[i].Width = 205; selectButtons[i].Height = 32;
                selectButtons[i].Click += delegate { SelectRegion(n); };
                Controls.Add(selectButtons[i]);
                labels[i] = new Label();
                labels[i].Left = 230; labels[i].Top = 23 + i * 48;
                labels[i].Width = 185; labels[i].Text = "Área ainda não selecionada";
                Controls.Add(labels[i]);
            }
            Button start = new Button();
            start.Text = "Iniciar captura";
            start.Left = 15; start.Top = 120; start.Width = 125; start.Height = 32;
            start.Click += delegate { StartCapture(); };
            Controls.Add(start);
            Button stop = new Button();
            stop.Text = "Parar";
            stop.Left = 150; stop.Top = 120; stop.Width = 90; stop.Height = 32;
            stop.Click += delegate { if (timer != null) timer.Stop(); SetStatus("Captura pausada."); };
            Controls.Add(stop);
            status = new Label();
            status.Left = 15; status.Top = 165; status.Width = 390; status.Height = 35;
            status.Text = "Selecione uma área em cada gráfico. As janelas dos jogos devem ficar visíveis.";
            Controls.Add(status);
            timer = new System.Windows.Forms.Timer();
            timer.Interval = 1000;
            timer.Tick += delegate { CaptureBoth(); };
        }

        private void SelectRegion(int index)
        {
            Hide();
            using (SelectionForm picker = new SelectionForm())
            {
                if (picker.ShowDialog() == DialogResult.OK)
                {
                    regions[index] = picker.SelectedRectangle;
                    labels[index].Text = regions[index].Width + " x " + regions[index].Height;
                }
            }
            Show();
            Activate();
        }

        private void StartCapture()
        {
            if (regions[0].IsEmpty || regions[1].IsEmpty)
            {
                MessageBox.Show("Selecione as duas áreas antes de iniciar.", "Robô 1");
                return;
            }
            Directory.CreateDirectory(outputDir);
            EnsureHistoryFile(0);
            EnsureHistoryFile(1);
            StartLocalApi();
            timer.Start();
            SetStatus("Capturando os dois gráficos a cada segundo...");
        }


        private void EnsureHistoryFile(int index)
        {
            string csv = Path.Combine(outputDir, "grafico" + (index + 1) + "_historico.csv");
            if (!File.Exists(csv))
                File.WriteAllText(csv, "data_hora,multiplicador" + Environment.NewLine);
        }

        private void CaptureBoth()
        {
            try
            {
                for (int i = 0; i < 2; i++)
                {
                    using (Bitmap bmp = new Bitmap(regions[i].Width, regions[i].Height))
                    using (Graphics g = Graphics.FromImage(bmp))
                    {
                        g.CopyFromScreen(regions[i].Location, Point.Empty, regions[i].Size, CopyPixelOperation.SourceCopy);
                        SavePng(bmp, Path.Combine(outputDir, "grafico" + (i + 1) + "_atual.png"));
                        using (Bitmap prepared = PrepareForOcr(bmp))
                            SavePng(prepared, Path.Combine(outputDir, "grafico" + (i + 1) + "_ocr.png"));
                    }
                }
                RoundRead a = ReadRound(Path.Combine(outputDir, "grafico1_ocr.png"));
                RoundRead b = ReadRound(Path.Combine(outputDir, "grafico2_ocr.png"));
                SetStatus("Captura ativa · G1: " + ProcessRound(0, a) + " · G2: " + ProcessRound(1, b) + " · " + DateTime.Now.ToString("HH:mm:ss"));
            }
            catch (Exception ex)
            {
                timer.Stop();
                SetStatus("Falha na captura (" + ex.GetType().Name + "): " + ex.Message);
            }
        }

        private void SavePng(Bitmap image, string path)
        {
            // Grava por fluxo, evitando falhas do GDI+ ao salvar diretamente pelo caminho.
            using (FileStream stream = new FileStream(path, FileMode.Create, FileAccess.Write, FileShare.Read))
            {
                image.Save(stream, ImageFormat.Png);
                stream.Flush();
            }
        }

        private string ProcessRound(int index, RoundRead read)
        {
            // Registro flexível: salva na primeira leitura válida.
            // Mantém o bloqueio enquanto o aviso estiver visível para evitar
            // gravar o mesmo resultado a cada segundo.
            if (read == null || !read.EndMarkerFound)
            {
                roundRegistered[index] = false;
                pendingRoundValue[index] = null;
                pendingRoundCount[index] = 0;
                return "aguardando VOOU PARA LONGE";
            }

            if (roundRegistered[index])
                return String.IsNullOrEmpty(read.Multiplier)
                    ? "rodada já registrada"
                    : read.Multiplier + "x · rodada já registrada";

            if (String.IsNullOrEmpty(read.Multiplier))
                return "VOOU PARA LONGE · aguardando leitura";

            string value = read.Multiplier;
            SaveRound(index, value);
            roundRegistered[index] = true;
            pendingRoundValue[index] = value;
            pendingRoundCount[index] = 1;
            return value + "x · HISTÓRICO SALVO";
        }

        private RoundRead ReadRound(string imagePath)
        {
            string exe = Path.Combine(ocrDir, "tesseract.exe");
            string tessdata = Path.Combine(ocrDir, "tessdata");
            RoundRead result = new RoundRead();
            if (!File.Exists(exe) || !File.Exists(Path.Combine(tessdata, "eng.traineddata")))
                return result;
            try
            {
                ProcessStartInfo info = new ProcessStartInfo();
                info.FileName = exe;
                info.Arguments = "\"" + imagePath + "\" stdout -l eng --tessdata-dir \"" + tessdata + "\" --oem 1 --psm 6 tsv";
                info.WorkingDirectory = ocrDir;
                info.UseShellExecute = false;
                info.CreateNoWindow = true;
                info.RedirectStandardOutput = true;
                info.RedirectStandardError = true;
                using (Process p = Process.Start(info))
                {
                    string output = p.StandardOutput.ReadToEnd();
                    string error = p.StandardError.ReadToEnd();
                    if (!p.WaitForExit(5000) || p.ExitCode != 0) return result;

                    List<OcrWord> words = new List<OcrWord>();
                    string[] lines = output.Split(new char[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries);
                    foreach (string line in lines)
                    {
                        string[] parts = line.Split('\t');
                        if (parts.Length < 12 || parts[0] != "5") continue;
                        int top, height;
                        if (!Int32.TryParse(parts[7], out top) || !Int32.TryParse(parts[8], out height)) continue;
                        string word = parts[11].Trim();
                        if (word.Length > 0)
                        {
                            int left;
                            if (!Int32.TryParse(parts[6], out left)) continue;
                            words.Add(new OcrWord { Text = word.ToUpperInvariant(), Top = top, Left = left, Bottom = top + height });
                        }
                    }

                    // Tesseract pode juntar ou separar palavras; testa sequências de 1 a 5 tokens.
                    words.Sort(delegate(OcrWord x, OcrWord y) { int byTop = x.Top.CompareTo(y.Top); return byTop != 0 ? byTop : x.Left.CompareTo(y.Left); });
                    int markerBottom = -1;
                    for (int i = 0; i < words.Count && markerBottom < 0; i++)
                    {
                        string joined = "";
                        int bottom = words[i].Bottom;
                        for (int j = i; j < words.Count && j < i + 5; j++)
                        {
                            if (j > i && words[j].Top - words[j - 1].Bottom > 35) break;
                            joined += NormalizeOcrText(words[j].Text);
                            bottom = Math.Max(bottom, words[j].Bottom);
                            if (joined.Contains("VOOUPARALONGE"))
                            {
                                markerBottom = bottom;
                                break;
                            }
                        }
                    }

                    if (markerBottom < 0) return result;
                    result.EndMarkerFound = true;

                    // Procura um multiplicador abaixo do aviso; aceita o "x" separado pelo OCR.
                    for (int i = 0; i < words.Count; i++)
                    {
                        if (words[i].Top < markerBottom) continue;
                        string candidate = words[i].Text;
                        if (i + 1 < words.Count && words[i + 1].Top >= markerBottom &&
                            Regex.IsMatch(words[i + 1].Text, @"^[xX]$"))
                            candidate += "x";
                        string value = ParseMultiplier(candidate);
                        if (value != null && (candidate.IndexOf('x') >= 0 || candidate.IndexOf('X') >= 0))
                        {
                            result.Multiplier = value;
                            break;
                        }
                    }
                    return result;
                }
            }
            catch { return result; }
        }

        private string NormalizeOcrText(string value)
        {
            if (String.IsNullOrEmpty(value)) return "";
            string upper = value.ToUpperInvariant();
            upper = upper.Replace("0", "O");
            return Regex.Replace(upper, "[^A-Z]", "");
        }

        private void SaveRound(int index, string value)
        {
            string csv = Path.Combine(outputDir, "grafico" + (index + 1) + "_historico.csv");
            if (!File.Exists(csv)) File.AppendAllText(csv, "data_hora,multiplicador" + Environment.NewLine);
            DateTime now = DateTime.Now;
            string line = now.ToString("yyyy-MM-dd HH:mm:ss") + "," + value + Environment.NewLine;
            File.AppendAllText(csv, line);
            liveValues[index].Add(value);
            liveTimes[index].Add((long)(now.ToUniversalTime() - new DateTime(1970, 1, 1)).TotalMilliseconds);
        }

        private Bitmap PrepareForOcr(Bitmap source)
        {
            int scale = 3;
            Bitmap result = new Bitmap(source.Width * scale, source.Height * scale, PixelFormat.Format24bppRgb);
            using (Graphics g = Graphics.FromImage(result))
            {
                g.Clear(Color.Black);
                g.InterpolationMode = System.Drawing.Drawing2D.InterpolationMode.HighQualityBicubic;
                g.DrawImage(source, new Rectangle(0, 0, result.Width, result.Height));
            }
            for (int y = 0; y < result.Height; y++)
            for (int x = 0; x < result.Width; x++)
            {
                Color c = result.GetPixel(x, y);
                int luminance = (c.R * 299 + c.G * 587 + c.B * 114) / 1000;
                result.SetPixel(x, y, luminance > 145 ? Color.White : Color.Black);
            }
            return result;
        }

        private List<string> ReadMultipliers(string imagePath)
        {
            string exe = Path.Combine(ocrDir, "tesseract.exe");
            string tessdata = Path.Combine(ocrDir, "tessdata");
            if (!File.Exists(exe) || !File.Exists(Path.Combine(tessdata, "eng.traineddata")))
                return new List<string>();
            try
            {
                ProcessStartInfo info = new ProcessStartInfo();
                info.FileName = exe;
                info.Arguments = "\"" + imagePath + "\" stdout -l eng --tessdata-dir \"" + tessdata + "\" --oem 1 --psm 6 -c tessedit_char_whitelist=0123456789.,xX";
                info.WorkingDirectory = ocrDir;
                info.UseShellExecute = false;
                info.CreateNoWindow = true;
                info.RedirectStandardOutput = true;
                info.RedirectStandardError = true;
                using (Process p = Process.Start(info))
                {
                    string output = p.StandardOutput.ReadToEnd();
                    string error = p.StandardError.ReadToEnd();
                    if (!p.WaitForExit(5000)) { p.Kill(); return new List<string>(); }
                    if (p.ExitCode != 0) return new List<string>();
                    return ParseMultipliers(output);
                }
            }
            catch { return new List<string>(); }
        }

        public static List<string> ParseMultipliers(string raw)
        {
            List<string> values = new List<string>();
            if (String.IsNullOrEmpty(raw)) return values;
            MatchCollection matches = Regex.Matches(raw.Replace(',', '.'), @"(?<![0-9])([0-9]{1,4}(?:\.[0-9]{1,2})?)[ ]*[xX]");
            foreach (Match m in matches)
            {
                decimal value;
                if (Decimal.TryParse(m.Groups[1].Value, NumberStyles.AllowDecimalPoint, CultureInfo.InvariantCulture, out value)
                    && value >= 1.0m && value <= 10000m)
                    values.Add(value.ToString("0.00", CultureInfo.InvariantCulture));
            }
            return values;
        }

        public static string ParseMultiplier(string raw)
        {
            if (String.IsNullOrEmpty(raw)) return null;
            Match m = Regex.Match(raw.Replace(',', '.'), @"(?<![0-9])([0-9]{1,4}(?:\.[0-9]{1,2})?)[ ]*[xX]?");
            if (!m.Success) return null;
            decimal value;
            if (!Decimal.TryParse(m.Groups[1].Value, NumberStyles.AllowDecimalPoint, CultureInfo.InvariantCulture, out value)) return null;
            if (value < 1.0m || value > 10000m) return null;
            return value.ToString("0.00", CultureInfo.InvariantCulture);
        }

        private void StartLocalApi()
        {
            if (apiRunning) return;
            try
            {
                apiListener = new TcpListener(IPAddress.Loopback, 8765);
                apiListener.Start();
                apiRunning = true;
                apiThread = new Thread(LocalApiLoop);
                apiThread.IsBackground = true;
                apiThread.Start();
                SetStatus("API local ativa em 127.0.0.1:8765 · iniciando captura...");
            }
            catch (Exception ex)
            {
                apiRunning = false;
                SetStatus("API local indisponível: " + ex.Message);
            }
        }

        private void LocalApiLoop()
        {
            while (apiRunning)
            {
                try
                {
                    TcpClient client = apiListener.AcceptTcpClient();
                    ThreadPool.QueueUserWorkItem(delegate(object state) { HandleApiClient((TcpClient)state); }, client);
                }
                catch { if (!apiRunning) break; }
            }
        }

        private void HandleApiClient(TcpClient client)
        {
            using (client)
            {
                try
                {
                    NetworkStream stream = client.GetStream();
                    stream.ReadTimeout = 2000;
                    StreamReader reader = new StreamReader(stream, Encoding.ASCII);
                    string request = reader.ReadLine();
                    string line;
                    while (!String.IsNullOrEmpty(line = reader.ReadLine())) { }
                    string body = "{}";
                    if (request != null && request.StartsWith("GET /api/history"))
                        body = BuildHistoryJson();
                    byte[] data = Encoding.UTF8.GetBytes(body);
                    string headers = "HTTP/1.1 200 OK\r\nContent-Type: application/json; charset=utf-8\r\nAccess-Control-Allow-Origin: *\r\nCache-Control: no-store\r\nConnection: close\r\nContent-Length: " + data.Length + "\r\n\r\n";
                    byte[] head = Encoding.ASCII.GetBytes(headers);
                    stream.Write(head, 0, head.Length);
                    stream.Write(data, 0, data.Length);
                    stream.Flush();
                }
                catch { }
            }
        }

        private string BuildHistoryJson()
        {
            StringBuilder json = new StringBuilder();
            json.Append("{\"graph1\":[");
            AppendGraphJson(json, 0);
            json.Append("],\"graph2\":[");
            AppendGraphJson(json, 1);
            json.Append("]}");
            return json.ToString();
        }

        private void AppendGraphJson(StringBuilder json, int index)
        {
            for (int i = 0; i < liveValues[index].Count; i++)
            {
                if (i > 0) json.Append(",");
                json.Append("{\"v\":").Append(liveValues[index][i]);
                json.Append(",\"t\":").Append(liveTimes[index][i]).Append("}");
            }
        }

        protected override void OnFormClosed(FormClosedEventArgs e)
        {
            apiRunning = false;
            try { if (apiListener != null) apiListener.Stop(); } catch { }
            base.OnFormClosed(e);
        }

        private void SetStatus(string value) { status.Text = value; }
    }

    public class SelectionForm : Form
    {
        private Point start;
        private Point finish;
        private bool dragging;
        public Rectangle SelectedRectangle { get; private set; }

        public SelectionForm()
        {
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.Manual;
            Bounds = SystemInformation.VirtualScreen;
            TopMost = true;
            BackColor = Color.Black;
            Opacity = 0.35;
            Cursor = Cursors.Cross;
            DoubleBuffered = true;
            MouseDown += delegate(object sender, MouseEventArgs e) { if (e.Button == MouseButtons.Left) { start = e.Location; finish = e.Location; dragging = true; Invalidate(); } };
            MouseMove += delegate(object sender, MouseEventArgs e) { if (dragging) { finish = e.Location; Invalidate(); } };
            MouseUp += delegate(object sender, MouseEventArgs e) {
                if (dragging) {
                    dragging = false;
                    Rectangle r = MakeRect(start, finish);
                    SelectedRectangle = new Rectangle(r.Left + Bounds.Left, r.Top + Bounds.Top, r.Width, r.Height);
                    DialogResult = r.Width > 10 && r.Height > 10 ? DialogResult.OK : DialogResult.Cancel;
                    Close();
                }
            };
            KeyDown += delegate(object sender, KeyEventArgs e) { if (e.KeyCode == Keys.Escape) { DialogResult = DialogResult.Cancel; Close(); } };
        }

        private Rectangle MakeRect(Point a, Point b)
        {
            return new Rectangle(Math.Min(a.X,b.X), Math.Min(a.Y,b.Y), Math.Abs(a.X-b.X), Math.Abs(a.Y-b.Y));
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            base.OnPaint(e);
            e.Graphics.DrawString("Arraste para marcar a área do multiplicador. ESC cancela.", new Font("Arial", 16, FontStyle.Bold), Brushes.White, 20, 20);
            if (dragging) {
                Rectangle r = MakeRect(start, finish);
                e.Graphics.DrawRectangle(new Pen(Color.Lime, 3), r);
            }
        }
    }
}
