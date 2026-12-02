/**
 * chatbot.js — Module AI (Tài)
 * Widget chatbot tư vấn nổi (FAB) cho PTV Mobile.
 */
(function () {
    'use strict';

    document.addEventListener('DOMContentLoaded', function () {
        const fabBtn      = document.getElementById('chatbot-fab-btn');
        const chatPanel   = document.getElementById('chatbot-panel');
        const closeBtn    = document.getElementById('chatbot-close-btn');
        const messagesEl  = document.getElementById('chatbot-messages');
        const inputEl     = document.getElementById('chatbot-input');
        const sendBtn     = document.getElementById('chatbot-send-btn');

        if (!fabBtn || !chatPanel || !messagesEl || !inputEl || !sendBtn) return;

        // ── Context path ──────────────────────────────────────────
        const ctx = document.querySelector('meta[name="ctx"]')?.content
            || (document.querySelector('[data-context]')?.dataset.context)
            || '';

        // ── Toggle Panel ──────────────────────────────────────────
        fabBtn.addEventListener('click', function () {
            const isHidden = chatPanel.hidden;
            chatPanel.hidden = !isHidden;
            fabBtn.setAttribute('aria-expanded', String(isHidden));
            if (isHidden) {
                setTimeout(function () { inputEl.focus(); }, 100);
                scrollMessages();
            }
        });

        if (closeBtn) {
            closeBtn.addEventListener('click', function () {
                chatPanel.hidden = true;
                fabBtn.setAttribute('aria-expanded', 'false');
            });
        }

        // ── Send Message ──────────────────────────────────────────
        function sendMessage() {
            const text = inputEl.value.trim();
            if (!text || sendBtn.disabled) return;

            appendBubble(text, 'user');
            inputEl.value = '';
            inputEl.disabled = true;
            sendBtn.disabled = true;

            const typingEl = showTyping();

            fetch(ctx + '/api/ai/chat', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                credentials: 'same-origin',
                body: JSON.stringify({ message: text })
            })
                .then(function (res) {
                    if (!res.ok) throw new Error('HTTP ' + res.status);
                    return res.json();
                })
                .then(function (data) {
                    removeTyping(typingEl);
                    appendBubble(data.reply || 'Xin lỗi, không có phản hồi.', 'bot');

                    // Render danh sách thẻ sản phẩm gợi ý (kèm nút "Xem chi tiết")
                    if (data.productCards && data.productCards.length > 0) {
                        appendRichProductCards(data.productCards);
                    } else if (data.suggestedProducts && data.suggestedProducts.length > 0) {
                        appendLegacyProductSuggestions(data.suggestedProducts);
                    }
                })
                .catch(function (err) {
                    console.warn('[Chatbot] Error:', err);
                    removeTyping(typingEl);
                    appendBubble(
                        'Xin lỗi, đã xảy ra lỗi kết nối. Vui lòng thử lại sau. 🙏',
                        'bot'
                    );
                })
                .finally(function () {
                    inputEl.disabled = false;
                    sendBtn.disabled = false;
                    inputEl.focus();
                });
        }

        sendBtn.addEventListener('click', sendMessage);
        inputEl.addEventListener('keydown', function (e) {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                sendMessage();
            }
        });

        // ── Markdown & Table Formatter ────────────────────────────
        function formatMessageHtml(raw) {
            if (!raw) return '';
            // 1. Escape HTML an toàn
            let s = raw
                .replace(/&/g, '&amp;')
                .replace(/</g, '&lt;')
                .replace(/>/g, '&gt;');

            // 2. Chuyển đổi định dạng bold **chữ đậm**
            s = s.replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>');

            // 3. Xử lý triệt để trường hợp AI xuất bảng markdown (|...|)
            const lines = s.split(/\r?\n/);
            const cleaned = [];
            for (let line of lines) {
                const tr = line.trim();
                // Bỏ dòng gạch ngang ngăn cách bảng (|---|---|)
                if (/^\|[-|\s:]+\|$/.test(tr)) {
                    continue;
                }
                // Nếu là dòng bảng (| col1 | col2 | ...)
                if (tr.startsWith('|') && tr.endsWith('|')) {
                    const cols = tr.split('|').map(function (c) { return c.trim(); }).filter(function (c) { return c.length > 0; });
                    if (cols.length >= 2) {
                        const c0 = cols[0].toLowerCase();
                        const c1 = cols[1].toLowerCase();
                        // Bỏ qua dòng tiêu đề bảng bất kể AI dùng từ gì (id, mẫu, tên, sản phẩm, model, stt,...)
                        if (c0 === 'id' || c0 === 'stt' || c0.includes('mẫu') || c0.includes('tên') || c1.includes('mẫu') || c1.includes('tên') || c1.includes('sản phẩm') || c1.includes('giá')) {
                            continue;
                        }
                        // Format lại thành dòng đọc đẹp mắt kèm icon điện thoại
                        line = '📱 <strong>' + cols.slice(0, 3).join('</strong> — ') + (cols.length > 3 ? (' (' + cols.slice(3).join(', ') + ')') : '');
                    }
                }
                cleaned.push(line);
            }
            s = cleaned.join('\n');

            // 4. Chuyển đổi xuống dòng
            s = s.replace(/\n\n+/g, '<br><br>').replace(/\n/g, '<br>');

            return s;
        }

        // ── Helper: Copy Text (HTTPS + HTTP LAN fallback) ─────────
        function copyToClipboard(rawText, btn) {
            const onCopied = function () {
                const orig = btn.textContent;
                btn.textContent = 'Đã chép ✓';
                btn.classList.add('is-copied');
                setTimeout(function () {
                    btn.textContent = orig;
                    btn.classList.remove('is-copied');
                }, 1500);
            };
            if (navigator.clipboard && window.isSecureContext) {
                navigator.clipboard.writeText(rawText).then(onCopied).catch(function () {
                    fallbackCopy(rawText, onCopied);
                });
            } else {
                fallbackCopy(rawText, onCopied);
            }
        }

        function fallbackCopy(rawText, done) {
            const ta = document.createElement('textarea');
            ta.value = rawText;
            ta.setAttribute('readonly', '');
            ta.style.position = 'fixed';
            ta.style.opacity = '0';
            document.body.appendChild(ta);
            ta.select();
            try {
                document.execCommand('copy');
                done();
            } catch (e) {
                console.warn('[Chatbot] Copy failed:', e);
            }
            document.body.removeChild(ta);
        }

        // ── Helper: Append Bubble ─────────────────────────────────
        function appendBubble(text, who) {
            const div = document.createElement('div');
            div.className = who === 'user' ? 'chatbot-bubble-user' : 'chatbot-bubble-bot';

            const content = document.createElement('div');
            content.className = 'chatbot-bubble-content';
            if (who === 'bot') {
                content.innerHTML = formatMessageHtml(text);
            } else {
                content.textContent = text;
            }
            div.appendChild(content);

            const copyBtn = document.createElement('button');
            copyBtn.type = 'button';
            copyBtn.className = 'chatbot-copy-btn';
            copyBtn.setAttribute('aria-label', 'Sao chép tin nhắn');
            copyBtn.textContent = 'Sao chép';
            copyBtn.addEventListener('click', function () {
                copyToClipboard(text, copyBtn);
            });
            div.appendChild(copyBtn);

            messagesEl.appendChild(div);
            scrollMessages();
        }

        function resolveProductImageUrl(rawUrl) {
            if (!rawUrl || typeof rawUrl !== 'string' || !rawUrl.trim()) {
                return null;
            }
            const trimmed = rawUrl.trim();
            if (trimmed.startsWith('http://') || trimmed.startsWith('https://') || trimmed.startsWith('data:')) {
                return trimmed;
            }
            if (trimmed.startsWith('/')) {
                return ctx + trimmed;
            }
            if (trimmed.startsWith('images/') || trimmed.startsWith('uploads/')) {
                return ctx + '/' + trimmed;
            }
            return ctx + '/uploads/products/' + trimmed;
        }

        // ── Helper: Safe Product Card Builder (anti-XSS) ──────────
        function createSuggestionCardElement(productId, titleText, priceText, imageUrl) {
            const safeId = Number(productId);
            if (!Number.isInteger(safeId) || safeId <= 0) {
                return null;
            }
            const a = document.createElement('a');
            a.className = 'chatbot-suggestion-card';
            a.href = ctx + '/products/' + safeId;
            a.target = '_blank';
            a.rel = 'noopener noreferrer';
            a.title = 'Xem chi tiết ' + titleText;

            // Product thumbnail image with fallback
            const mediaWrap = document.createElement('div');
            mediaWrap.className = 'chatbot-card-thumb';

            const resolvedUrl = resolveProductImageUrl(imageUrl);
            const fallbackSvg = "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='48' height='48' viewBox='0 0 24 24' fill='none' stroke='%2394a3b8' stroke-width='1.5'%3E%3Crect x='5' y='2' width='14' height='20' rx='2'/%3E%3Cline x1='12' y1='18' x2='12.01' y2='18'/%3E%3C/svg%3E";

            const img = document.createElement('img');
            img.src = resolvedUrl || fallbackSvg;
            img.alt = titleText || 'Ảnh sản phẩm';
            img.loading = 'lazy';
            img.onerror = function () {
                if (this.src !== fallbackSvg) {
                    this.src = fallbackSvg;
                }
            };
            mediaWrap.appendChild(img);

            const info = document.createElement('div');
            info.className = 'chatbot-card-info';

            const nameEl = document.createElement('div');
            nameEl.className = 'chatbot-card-name';
            nameEl.textContent = titleText;

            const metaEl = document.createElement('div');
            metaEl.className = 'chatbot-card-meta';

            if (priceText) {
                const priceEl = document.createElement('span');
                priceEl.className = 'chatbot-card-price';
                priceEl.textContent = priceText;
                metaEl.appendChild(priceEl);
            }

            const btnEl = document.createElement('span');
            btnEl.className = 'chatbot-card-btn';
            btnEl.textContent = 'Xem chi tiết ➔';
            metaEl.appendChild(btnEl);

            info.appendChild(nameEl);
            info.appendChild(metaEl);

            a.appendChild(mediaWrap);
            a.appendChild(info);
            return a;
        }

        function createSuggestionRowHeader(titleText) {
            const label = document.createElement('div');
            label.className = 'chatbot-suggestion-title';
            const icon = document.createElement('span');
            icon.textContent = '📌';
            const strong = document.createElement('strong');
            strong.textContent = ' ' + titleText;
            label.appendChild(icon);
            label.appendChild(strong);
            return label;
        }

        // ── Helper: Rich Product Suggestion Cards ──────────────────
        function appendRichProductCards(cards) {
            const wrap = document.createElement('div');
            wrap.className = 'chatbot-suggestion-row';
            wrap.appendChild(createSuggestionRowHeader('Gợi ý xem chi tiết sản phẩm:'));

            cards.slice(0, 4).forEach(function (p) {
                const name = p && p.name != null ? String(p.name) : ('Sản phẩm #' + (p && p.id ? p.id : ''));
                const price = p && p.price != null ? String(p.price) : '';
                const img = p && p.imageUrl ? String(p.imageUrl) : '';
                const card = createSuggestionCardElement(p && p.id, name, price, img);
                if (card) {
                    wrap.appendChild(card);
                }
            });

            messagesEl.appendChild(wrap);
            scrollMessages();
        }

        // ── Helper: Legacy Product Suggestions ─────────────────────
        function appendLegacyProductSuggestions(ids) {
            const wrap = document.createElement('div');
            wrap.className = 'chatbot-suggestion-row';
            wrap.appendChild(createSuggestionRowHeader('Gợi ý xem chi tiết:'));

            ids.slice(0, 4).forEach(function (id) {
                const card = createSuggestionCardElement(id, 'Sản phẩm #' + Number(id), '', null);
                if (card) {
                    wrap.appendChild(card);
                }
            });

            messagesEl.appendChild(wrap);
            scrollMessages();
        }

        // ── Helper: Typing indicator ──────────────────────────────
        function showTyping() {
            const div = document.createElement('div');
            div.className = 'chatbot-typing';
            div.innerHTML = '<span></span><span></span><span></span>';
            messagesEl.appendChild(div);
            scrollMessages();
            return div;
        }

        function removeTyping(el) {
            if (el && el.parentNode) el.parentNode.removeChild(el);
        }

        function scrollMessages() {
            setTimeout(function () {
                messagesEl.scrollTop = messagesEl.scrollHeight;
            }, 30);
        }
    });
})();
