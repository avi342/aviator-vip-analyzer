using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Windows.Forms;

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
            timer.Start();
            SetStatus("Capturando os dois gráficos a cada segundo...");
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
                    }
                }
                SetStatus("Captura OK · " + DateTime.Now.ToString("HH:mm:ss") + " · dois gráficos salvos.");
            }
            catch (Exception ex)
            {
                timer.Stop();
                SetStatus("Falha na captura: " + ex.Message);
            }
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
