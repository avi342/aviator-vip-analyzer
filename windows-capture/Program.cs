using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Windows.Forms;
using System.Diagnostics;
using System.Globalization;
using System.Text.RegularExpressions;
using System.Collections.Generic;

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
        private Timer timer;
        private string outputDir = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "capturas");
        private Label status;
        private string ocrDir = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "ocr");
        private string[] lastSavedValue = new string[2];
        private string[] pendingValue = new string[2];
        private int[] pendingCount = new int[2];
        private int[] emptyReadCount = new int[2];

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
            timer = new Timer();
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
                        bmp.Save(Path.Combine(outputDir, "grafico" + (i + 1) + "_atual.png"), ImageFormat.Png);
                        using (Bitmap prepared = PrepareForOcr(bmp))
                            prepared.Save(Path.Combine(outputDir, "grafico" + (i + 1) + "_ocr.png"), ImageFormat.Png);
                    }
                }
                List<string> a = ReadMultipliers(Path.Combine(outputDir, "grafico1_ocr.png"));
                List<string> b = ReadMultipliers(Path.Combine(outputDir, "grafico2_ocr.png"));
                SetStatus("Captura ativa · G1: " + ProcessSequence(0, a) + " · G2: " + ProcessSequence(1, b) + " · " + DateTime.Now.ToString("HH:mm:ss"));
            }
            catch (Exception ex)
            {
                timer.Stop();
                SetStatus("Falha na captura: " + ex.Message);
            }
        }

        private string ProcessSequence(int index, List<string> current)
        {
            if (current == null || current.Count == 0)
            {
                emptyReadCount[index]++;
                pendingValue[index] = null;
                pendingCount[index] = 0;
                // Uma tela sem multiplicador por alguns segundos pode indicar a transição entre rodadas.
                // Só então liberamos um valor igual para ser registrado novamente.
                if (emptyReadCount[index] >= 3)
                {
                    lastSavedValue[index] = null;
                    return "aguardando resultado · confira zoom/posição se persistir";
                }
                return "transição/sem leitura";
            }
            emptyReadCount[index] = 0;

            // Cada área selecionada mostra um único multiplicador atual.
            // Exigimos duas leituras iguais consecutivas antes de gravar.
            string value = current[0];
            if (pendingValue[index] == value) pendingCount[index]++;
            else
            {
                pendingValue[index] = value;
                pendingCount[index] = 1;
            }

            if (pendingCount[index] < 2)
                return value + "x confirmando leitura";

            if (lastSavedValue[index] == value)
                return value + "x já registrado";

            SaveRound(index, value);
            lastSavedValue[index] = value;
            return value + "x HISTÓRICO SALVO";
        }

        private void SaveRound(int index, string value)
        {
            string csv = Path.Combine(outputDir, "grafico" + (index + 1) + "_historico.csv");
            if (!File.Exists(csv)) File.AppendAllText(csv, "data_hora,multiplicador" + Environment.NewLine);
            string line = DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss") + "," + value + Environment.NewLine;
            File.AppendAllText(csv, line);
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
