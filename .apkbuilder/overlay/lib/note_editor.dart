import 'package:flutter/cupertino.dart';
import 'package:liquid_glass_widgets/liquid_glass_widgets.dart';

/// شاشة كتابة ملاحظة جديدة (تفتح من زر القلم بالقائمة الرئيسية).
///
/// الواجهة: زر رجوع يمين، وعلى اليسار زر ✓ وردي + كبسولة (قائمة ⋯ + مشاركة)،
/// حقل كتابة بمؤشر وردي، وشريط تنسيق زجاجي فوق الكيبورد.
class NoteEditorPage extends StatefulWidget {
  const NoteEditorPage({super.key, required this.onChanged});

  /// يُنادى بكل تغيير بالنص، حتى تعرف الصفحة الرئيسية النص النهائي عند الرجوع.
  final ValueChanged<String> onChanged;

  @override
  State<NoteEditorPage> createState() => _NoteEditorPageState();
}

class _NoteEditorPageState extends State<NoteEditorPage> {
  static const _accent = Color(0xFFF0287E);

  final _controller = TextEditingController();
  final _focus = FocusNode();

  Animation<double>? _routeAnimation;
  bool _focusScheduled = false;

  @override
  void initState() {
    super.initState();
    _controller.addListener(() => widget.onChanged(_controller.text));
  }

  /// الكيبورد ما يطلع إلا بعد ما ينتهي انيميشن فتح الصفحة (بدل autofocus
  /// اللي يطلعه من أول لحظة ويخرب الانيميشن).
  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (_focusScheduled) return;
    _focusScheduled = true;

    final animation = ModalRoute.of(context)?.animation;
    if (animation == null || animation.isCompleted) {
      WidgetsBinding.instance.addPostFrameCallback((_) {
        if (mounted) _focus.requestFocus();
      });
      return;
    }
    _routeAnimation = animation;
    animation.addStatusListener(_onRouteStatus);
  }

  void _onRouteStatus(AnimationStatus status) {
    if (status != AnimationStatus.completed) return;
    _routeAnimation?.removeStatusListener(_onRouteStatus);
    _routeAnimation = null;
    if (mounted) _focus.requestFocus();
  }

  @override
  void dispose() {
    _routeAnimation?.removeStatusListener(_onRouteStatus);
    _controller.dispose();
    _focus.dispose();
    super.dispose();
  }

  // ── الأفعال ───────────────────────────────────────────────────────────────

  void _back() => Navigator.of(context).maybePop();

  /// زر ✓ : يسكّر الكيبورد.
  void _done() => _focus.unfocus();

  /// يضيف [prefix] بداية السطر الحالي (للقوائم النقطية وقائمة المهام).
  void _insertAtLineStart(String prefix) {
    final text = _controller.text;
    final sel = _controller.selection;
    final int pos =
        sel.isValid ? sel.baseOffset.clamp(0, text.length).toInt() : text.length;
    final lineStart = pos == 0 ? 0 : text.lastIndexOf('\n', pos - 1) + 1;
    _controller.value = TextEditingValue(
      text: text.replaceRange(lineStart, lineStart, prefix),
      selection: TextSelection.collapsed(offset: pos + prefix.length),
    );
    _focus.requestFocus();
  }

  /// حذف الملاحظة: نفرّغ النص (فما تنحفظ) ونرجع.
  void _delete() {
    _controller.clear();
    Future<void>.delayed(const Duration(milliseconds: 250), () {
      if (mounted) _back();
    });
  }

  // ── القائمة (⋯) ───────────────────────────────────────────────────────────

  List<Widget> _menuItems() {
    const chevron = Icon(
      CupertinoIcons.chevron_left,
      size: 16,
      color: CupertinoColors.systemGrey,
    );
    return [
      // الصف العلوي: مسح ضوئي / تثبيت / قفل (بالعربي أول عنصر يكون يمين)
      _QuickActions(
        actions: [
          _QuickAction(
            icon: CupertinoIcons.camera,
            label: 'مسح ضوئي',
            onTap: () {},
          ),
          _QuickAction(
            icon: CupertinoIcons.pin,
            label: 'تثبيت',
            onTap: () {},
          ),
          _QuickAction(
            icon: CupertinoIcons.lock,
            label: 'قفل',
            onTap: () {},
          ),
        ],
      ),
      GlassMenuDivider(),
      GlassMenuItem(
        title: 'بحث في الملاحظة',
        icon: const Icon(CupertinoIcons.search),
        onTap: () {},
      ),
      GlassMenuItem(
        title: 'نقل الملاحظة',
        icon: const Icon(CupertinoIcons.folder),
        onTap: () {},
      ),
      GlassMenuItem(
        title: 'تلخيص',
        icon: const Icon(CupertinoIcons.text_alignleft),
        onTap: () {},
      ),
      GlassMenuItem(
        title: 'خيارات الملاحظة',
        icon: const Icon(CupertinoIcons.slider_horizontal_3),
        trailing: chevron,
        onTap: () {},
      ),
      GlassMenuItem(
        title: 'النتائج الحسابية',
        subtitle: 'اقتراح النتيجة',
        icon: const Icon(CupertinoIcons.sparkles),
        trailing: chevron,
        onTap: () {},
      ),
      GlassMenuItem(
        title: 'استيراد Markdown',
        icon: const Icon(CupertinoIcons.arrow_down_to_line_alt),
        onTap: () {},
      ),
      GlassMenuDivider(),
      GlassMenuItem(
        title: 'حذف',
        icon: const Icon(CupertinoIcons.trash),
        isDestructive: true,
        onTap: _delete,
      ),
    ];
  }

  // ── البناء ────────────────────────────────────────────────────────────────

  @override
  Widget build(BuildContext context) {
    final topPad = MediaQuery.paddingOf(context).top + 44 + 12;
    final keyboardOpen = MediaQuery.viewInsetsOf(context).bottom > 0;

    return GlassScaffold(
      background: const ColoredBox(color: Color(0xFF000000)),
      statusBarStyle: GlassStatusBarStyle.light,
      // GlassAppBar.pinned: نفس الـ id للأزرار المشتركة مع الصفحة الرئيسية
      // ('back' و 'more') حتى تنتقل بانيميشن المكتبة: الدائرة ⋯ تتمدد لكبسولة
      // (⋯ + مشاركة) وتطلع منها دائرة ✓ الوردية بجسر زجاجي.
      // بالعربي أول عنصر يكون يمين: مشاركة ثم ⋯ ثم ✓ (أقصى اليسار).
      appBar: GlassAppBar.pinned(
        backButton: false,
        // اليمين: رجوع
        leading: [
          GlassBarItem.icon(
            icon: const Icon(CupertinoIcons.chevron_right),
            id: 'back',
            onTap: _back,
          ),
        ],
        actions: [
          GlassBarItem.icon(
            icon: const Icon(CupertinoIcons.share),
            id: 'share',
            onTap: () {},
          ),
          // الكبسولة كلها (⋯ + مشاركة) تتحول للقائمة وترجع إلها
          GlassBarItem.menu(
            icon: const Icon(CupertinoIcons.ellipsis),
            id: 'more',
            menuWidth: 250,
            menuItems: _menuItems(),
          ),
          // ✓ وردي منفصل
          GlassBarItem.icon(
            icon: const Icon(CupertinoIcons.checkmark),
            id: 'done',
            onTap: _done,
            style: GlassBarItemStyle.prominent,
            tintColor: _accent,
          ),
        ],
      ),
      // شريط التنسيق: السكافولد يرفعه فوق الكيبورد تلقائياً
      bottomBarHeight: 64,
      // الشريط يظهر (يتجسّد) مع الكيبورد بس، مثل الفيديو
      bottomBar: GlassMaterialize(
        visible: keyboardOpen,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 6, 16, 8),
          child: Center(
            child: GlassButtonGroup.icons(
              borderRadius: 26,
              itemPadding:
                  const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
              items: [
                // بالعربي أول عنصر يكون يمين: Aa ثم القائمة … وآخر شي B يسار
                GlassButtonGroupItem(
                  icon: const Icon(CupertinoIcons.textformat),
                  onTap: () {},
                ),
                GlassButtonGroupItem(
                  icon: const Icon(CupertinoIcons.checkmark_square),
                  onTap: () => _insertAtLineStart('☐ '),
                ),
                GlassButtonGroupItem(
                  icon: const Icon(CupertinoIcons.rectangle_grid_2x2),
                  onTap: () {},
                ),
                GlassButtonGroupItem(
                  icon: const Icon(CupertinoIcons.paperclip),
                  onTap: () {},
                ),
                GlassButtonGroupItem(
                  icon: const Icon(CupertinoIcons.list_bullet),
                  onTap: () => _insertAtLineStart('• '),
                ),
                GlassButtonGroupItem(
                  icon: const Icon(CupertinoIcons.bold),
                  onTap: () {},
                ),
              ],
            ),
          ),
        ),
      ),
      body: GestureDetector(
        behavior: HitTestBehavior.translucent,
        onTap: () => _focus.requestFocus(),
        child: SingleChildScrollView(
          padding: EdgeInsets.fromLTRB(20, topPad, 20, 64 + 24),
          child: CupertinoTextField(
            controller: _controller,
            focusNode: _focus,
            autofocus: false, // الفوكس ينطى بعد انتهاء الانيميشن (didChangeDependencies)
            decoration: null,
            padding: EdgeInsets.zero,
            minLines: 18,
            maxLines: null,
            keyboardType: TextInputType.multiline,
            textInputAction: TextInputAction.newline,
            cursorColor: _accent,
            style: const TextStyle(
              fontSize: 18,
              height: 1.45,
              color: CupertinoColors.white,
            ),
          ),
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────────────────────────────────────
// صف الأفعال السريعة أعلى القائمة
// ─────────────────────────────────────────────────────────────────────────────

class _QuickAction {
  const _QuickAction({
    required this.icon,
    required this.label,
    required this.onTap,
  });

  final IconData icon;
  final String label;
  final VoidCallback onTap;
}

/// GlassMenu يحسب ارتفاع العناصر المخصصة من preferredSize.
class _QuickActions extends StatelessWidget implements PreferredSizeWidget {
  const _QuickActions({required this.actions});

  final List<_QuickAction> actions;

  @override
  Size get preferredSize => const Size.fromHeight(76);

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 76,
      child: Row(
        children: [
          for (final a in actions)
            Expanded(
              child: GestureDetector(
                behavior: HitTestBehavior.opaque,
                onTap: () {
                  // يسكّر القائمة (Escape = ضغطة على الخلفية بالمكتبة)
                  Actions.maybeInvoke(context, const DismissIntent());
                  a.onTap();
                },
                child: Column(
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                    Icon(a.icon, size: 24, color: CupertinoColors.white),
                    const SizedBox(height: 6),
                    Text(
                      a.label,
                      style: const TextStyle(
                        fontSize: 12,
                        color: CupertinoColors.systemGrey,
                      ),
                    ),
                  ],
                ),
              ),
            ),
        ],
      ),
    );
  }
}
